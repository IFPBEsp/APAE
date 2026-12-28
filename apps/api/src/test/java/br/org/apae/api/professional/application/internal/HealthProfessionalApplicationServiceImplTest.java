package br.org.apae.api.professional.application.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.apae.api.auth.domain.model.User;
import br.org.apae.api.auth.domain.model.UserRole;
import br.org.apae.api.auth.domain.repository.UserRepository;
import br.org.apae.api.common.dto.address.UpdateAddressDTO;
import br.org.apae.api.common.dto.availability.request.CreateAvailabilityDTO;
import br.org.apae.api.common.dto.patient.response.documents.DocumentWithUrlResponseDTO;
import br.org.apae.api.common.dto.professional.request.CreateHealthProfessionalDTO;
import br.org.apae.api.common.dto.professional.request.UpdateHealthProfessionalDTO;
import br.org.apae.api.common.dto.professional.request.documents.CreateProfessionalDocumentsDTO;
import br.org.apae.api.common.dto.professional.response.HealthProfessionalResponseDTO;
import br.org.apae.api.common.dto.servicearea.request.UpdateServiceAreaDTO;
import br.org.apae.api.common.dto.servicearea.response.ServiceAreaResponseDTO;
import br.org.apae.api.documents.application.interfaces.DocumentApplicationService;
import br.org.apae.api.documents.domain.enums.DocumentCategory;
import br.org.apae.api.documents.domain.enums.DocumentType;
import br.org.apae.api.documents.interfaces.dto.DocumentDTO;
import br.org.apae.api.mocks.professional.HealthProfessionalMockDto;
import br.org.apae.api.professional.application.mappers.HealthProfessionalMapper;
import br.org.apae.api.professional.domain.exceptions.CpfConflictException;
import br.org.apae.api.professional.domain.exceptions.EmailConflictException;
import br.org.apae.api.professional.domain.exceptions.HealthProfessionalNotFoundException;
import br.org.apae.api.professional.domain.exceptions.IdentityDocumentConflictException;
import br.org.apae.api.professional.domain.exceptions.ProfessionalDocumentConflictException;
import br.org.apae.api.professional.domain.model.Availability;
import br.org.apae.api.professional.domain.model.HealthProfessional;
import br.org.apae.api.professional.domain.model.enums.Day;
import br.org.apae.api.professional.domain.model.enums.Shift;
import br.org.apae.api.professional.domain.repository.HealthProfessionalRepository;
import br.org.apae.api.servicearea.application.interfaces.ServiceAreaApplicationService;
import br.org.apae.api.servicearea.domain.model.ServiceArea;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Year;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@Tag("professional")
@Tag("unit")
@DisplayName("HealthProfessionalApplicationServiceImpl - Regras do serviço de profissionais")
class HealthProfessionalApplicationServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    // Segunda-feira, 02/03/2026 às 10:15 (America/Sao_Paulo = UTC-3 -> 13:15:00Z)
    private static final Instant FIXED_INSTANT = Instant.parse("2026-03-02T13:15:00Z");
    private static final LocalDate FIXED_TODAY = LocalDate.of(2026, 3, 2);

    private static final UUID PROFESSIONAL_ID = HealthProfessionalMockDto.PROFESSIONAL_ID_1;
    private static final UUID USER_ID = HealthProfessionalMockDto.USER_ID_1;

    @Mock
    private HealthProfessionalRepository repository;

    @Mock
    private HealthProfessionalMapper mapper;

    @Mock
    private ProfessionalDocumentsService documentsService;

    @Mock
    private ServiceAreaApplicationService serviceAreaApplicationService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private DocumentApplicationService documentService;

    private HealthProfessionalApplicationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new HealthProfessionalApplicationServiceImpl(
                repository,
                mapper,
                documentsService,
                serviceAreaApplicationService,
                userRepository,
                documentService,
                Clock.fixed(FIXED_INSTANT, ZONE)
        );
        ReflectionTestUtils.setField(service, "self", service);
    }

    private HealthProfessional createExistingProfessional() {
        User user = new User("prof@apae.org.br", "senha", "123.456.789-09", "João da Silva", UserRole.ATENDIMENTO);
        ReflectionTestUtils.setField(user, "id", USER_ID);
        ReflectionTestUtils.setField(user, "identityDocument", "123456789");
        ServiceArea area = new ServiceArea(1, "Fisioterapia");
        return new HealthProfessional(PROFESSIONAL_ID, user, area, "CREFITO-12345");
    }

    private UpdateHealthProfessionalDTO createUpdateDto(
            String email,
            String cpf,
            String identityDocument,
            String professionalDocument,
            String area
    ) {
        return new UpdateHealthProfessionalDTO(
                new UpdateServiceAreaDTO(area),
                "(83) 99999-9999",
                professionalDocument,
                email,
                cpf,
                "João da Silva Atualizado",
                identityDocument,
                new UpdateAddressDTO("Esperança", "58135-000", "PB", "Centro", "Rua A", "10", null),
                List.of(new CreateAvailabilityDTO("SEGUNDA", "MANHA"))
        );
    }

    private HealthProfessionalResponseDTO response(String photoId) {
        return new HealthProfessionalResponseDTO(null, null, "Profissional", null, null, null, null,
                null, null, true, null, null, List.of(), photoId, null);
    }

    @Nested
    @DisplayName("createProfessional")
    class CreateProfessionalTests {

        @Test
        @DisplayName("Deve cadastrar profissional, armazenar documentos e enviar foto quando informada")
        void shouldCreateProfessionalStoreDocumentsAndUploadPhoto() throws Exception {
            CreateHealthProfessionalDTO dto = HealthProfessionalMockDto.createHealthProfessionalRequest();
            CreateProfessionalDocumentsDTO docs = HealthProfessionalMockDto.createProfessionalDocumentsRequest();
            MockMultipartFile photoFile = new MockMultipartFile(
                    "profilePhoto", "foto.jpg", MediaType.IMAGE_JPEG_VALUE, "img".getBytes());

            ServiceAreaResponseDTO areaDto = HealthProfessionalMockDto.createServiceAreaResponsePsychology();
            HealthProfessional entity = createExistingProfessional();
            HealthProfessionalResponseDTO expectedResponse = HealthProfessionalMockDto.createProfessionalResponse1();
            UUID photoId = UUID.randomUUID();
            DocumentDTO storedPhoto = new DocumentDTO(
                    photoId, "DOCUMENTO_PROFESSIONAL/2026/FOTO/" + photoId,
                    DocumentCategory.PROFESSIONAL, DocumentType.PHOTO, PROFESSIONAL_ID.toString(), Year.of(2026));

            when(repository.existsByProfessionalDocument(dto.professionalDocument())).thenReturn(false);
            when(userRepository.existsByEmail(dto.email())).thenReturn(false);
            when(userRepository.existsByCpf(dto.cpf())).thenReturn(false);
            when(userRepository.existsByIdentityDocument(dto.identityDocument())).thenReturn(false);
            when(serviceAreaApplicationService.findServiceAreaByArea(dto.serviceArea().area())).thenReturn(areaDto);
            when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
            when(mapper.toEntity(eq(dto), eq(areaDto), any(User.class))).thenReturn(entity);
            when(repository.save(entity)).thenReturn(entity);
            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(entity));
            when(documentService.putDocument(any())).thenReturn(storedPhoto);
            when(mapper.toResponseDTO(entity)).thenReturn(expectedResponse);

            HealthProfessionalResponseDTO result = service.createProfessional(dto, docs, photoFile);

            assertSame(expectedResponse, result);
            assertEquals(photoId.toString(), entity.getProfilePhoto());
            verify(documentsService).storeProfessionalDocuments(entity, docs);
            verify(documentService).putDocument(any());
        }

        @Test
        @DisplayName("Deve lançar ProfessionalDocumentConflictException quando documento profissional já existir")
        void shouldThrowWhenProfessionalDocumentAlreadyExists() {
            CreateHealthProfessionalDTO dto = HealthProfessionalMockDto.createHealthProfessionalRequest();
            when(repository.existsByProfessionalDocument(dto.professionalDocument())).thenReturn(true);

            assertThrows(ProfessionalDocumentConflictException.class,
                    () -> service.createProfessional(dto, null, null));

            verify(userRepository, never()).save(any());
            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("Deve lançar EmailConflictException quando e-mail já existir")
        void shouldThrowWhenEmailAlreadyExists() {
            CreateHealthProfessionalDTO dto = HealthProfessionalMockDto.createHealthProfessionalRequest();
            when(repository.existsByProfessionalDocument(dto.professionalDocument())).thenReturn(false);
            when(userRepository.existsByEmail(dto.email())).thenReturn(true);

            assertThrows(EmailConflictException.class,
                    () -> service.createProfessional(dto, null, null));

            verify(userRepository, never()).save(any());
            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("Deve lançar CpfConflictException quando CPF já existir")
        void shouldThrowWhenCpfAlreadyExists() {
            CreateHealthProfessionalDTO dto = HealthProfessionalMockDto.createHealthProfessionalRequest();
            when(repository.existsByProfessionalDocument(dto.professionalDocument())).thenReturn(false);
            when(userRepository.existsByEmail(dto.email())).thenReturn(false);
            when(userRepository.existsByCpf(dto.cpf())).thenReturn(true);

            assertThrows(CpfConflictException.class,
                    () -> service.createProfessional(dto, null, null));

            verify(userRepository, never()).save(any());
            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("Deve lançar IdentityDocumentConflictException quando documento de identidade já existir")
        void shouldThrowWhenIdentityDocumentAlreadyExists() {
            CreateHealthProfessionalDTO dto = HealthProfessionalMockDto.createHealthProfessionalRequest();
            when(repository.existsByProfessionalDocument(dto.professionalDocument())).thenReturn(false);
            when(userRepository.existsByEmail(dto.email())).thenReturn(false);
            when(userRepository.existsByCpf(dto.cpf())).thenReturn(false);
            when(userRepository.existsByIdentityDocument(dto.identityDocument())).thenReturn(true);

            assertThrows(IdentityDocumentConflictException.class,
                    () -> service.createProfessional(dto, null, null));

            verify(userRepository, never()).save(any());
            verify(repository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("updateProfessional")
    class UpdateProfessionalTests {

        @Test
        @DisplayName("Deve atualizar profissional ignorando seus próprios dados nas checagens de conflito")
        void shouldUpdateProfessionalIgnoringOwnUniqueFields() {
            HealthProfessional existing = createExistingProfessional();
            UpdateHealthProfessionalDTO dto = createUpdateDto(
                    "PROF@APAE.ORG.BR", // mesmo e-mail (case-insensitive)
                    "123.456.789-09",   // mesmo CPF
                    "123456789",        // mesmo RG
                    "CREFITO-12345",    // mesmo documento profissional
                    "Psicologia"
            );
            ServiceAreaResponseDTO areaDto = HealthProfessionalMockDto.createServiceAreaResponsePsychology();
            HealthProfessionalResponseDTO expectedResponse = HealthProfessionalMockDto.createProfessionalResponse1();

            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(existing));
            when(userRepository.existsByIdentityDocumentAndIdNot("123456789", USER_ID)).thenReturn(false);
            when(repository.existsByProfessionalDocumentAndIdNot("CREFITO-12345", PROFESSIONAL_ID)).thenReturn(false);
            when(serviceAreaApplicationService.findServiceAreaByArea("Psicologia")).thenReturn(areaDto);
            when(mapper.updateEntityFromDto(existing, dto, areaDto)).thenReturn(existing);
            when(mapper.toResponseDTO(existing)).thenReturn(expectedResponse);

            HealthProfessionalResponseDTO result = service.updateProfessional(PROFESSIONAL_ID, dto);

            assertSame(expectedResponse, result);
            verify(userRepository, never()).existsByEmailAndIdNot(any(), any());
            verify(userRepository, never()).existsByCpfAndIdNot(any(), any());
            verify(userRepository).existsByIdentityDocumentAndIdNot("123456789", USER_ID);
            verify(repository).existsByProfessionalDocumentAndIdNot("CREFITO-12345", PROFESSIONAL_ID);
            verify(repository).save(existing);
        }

        @Test
        @DisplayName("Deve lançar HealthProfessionalNotFoundException quando profissional não existir")
        void shouldThrowWhenUpdatingNonExistentProfessional() {
            UpdateHealthProfessionalDTO dto = createUpdateDto(
                    "novo@apae.org.br", "123.456.789-09", "123456789", "CREFITO-12345", "Fisioterapia");
            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.empty());

            assertThrows(HealthProfessionalNotFoundException.class,
                    () -> service.updateProfessional(PROFESSIONAL_ID, dto));
        }

        @Test
        @DisplayName("Deve lançar EmailConflictException quando novo e-mail pertencer a outro usuário")
        void shouldThrowWhenUpdatedEmailConflictsWithAnotherUser() {
            HealthProfessional existing = createExistingProfessional();
            UpdateHealthProfessionalDTO dto = createUpdateDto(
                    "outro@apae.org.br", "123.456.789-09", "123456789", "CREFITO-12345", "Fisioterapia");

            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(existing));
            when(userRepository.existsByEmailAndIdNot("outro@apae.org.br", USER_ID)).thenReturn(true);

            assertThrows(EmailConflictException.class,
                    () -> service.updateProfessional(PROFESSIONAL_ID, dto));

            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("Deve lançar CpfConflictException quando novo CPF pertencer a outro usuário")
        void shouldThrowWhenUpdatedCpfConflictsWithAnotherUser() {
            HealthProfessional existing = createExistingProfessional();
            UpdateHealthProfessionalDTO dto = createUpdateDto(
                    "prof@apae.org.br", "987.654.321-00", "123456789", "CREFITO-12345", "Fisioterapia");

            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(existing));
            when(userRepository.existsByCpfAndIdNot("987.654.321-00", USER_ID)).thenReturn(true);

            assertThrows(CpfConflictException.class,
                    () -> service.updateProfessional(PROFESSIONAL_ID, dto));

            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("Deve lançar IdentityDocumentConflictException quando documento de identidade pertencer a outro usuário")
        void shouldThrowWhenUpdatedIdentityDocumentConflictsWithAnotherUser() {
            HealthProfessional existing = createExistingProfessional();
            UpdateHealthProfessionalDTO dto = createUpdateDto(
                    "prof@apae.org.br", "123.456.789-09", "999888777", "CREFITO-12345", "Fisioterapia");

            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(existing));
            when(userRepository.existsByIdentityDocumentAndIdNot("999888777", USER_ID)).thenReturn(true);

            assertThrows(IdentityDocumentConflictException.class,
                    () -> service.updateProfessional(PROFESSIONAL_ID, dto));

            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("Deve lançar ProfessionalDocumentConflictException quando documento profissional pertencer a outro profissional")
        void shouldThrowWhenUpdatedProfessionalDocumentConflictsWithAnotherProfessional() {
            HealthProfessional existing = createExistingProfessional();
            UpdateHealthProfessionalDTO dto = createUpdateDto(
                    "prof@apae.org.br", "123.456.789-09", "123456789", "CRP-99999", "Fisioterapia");

            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(existing));
            when(userRepository.existsByIdentityDocumentAndIdNot("123456789", USER_ID)).thenReturn(false);
            when(repository.existsByProfessionalDocumentAndIdNot("CRP-99999", PROFESSIONAL_ID)).thenReturn(true);

            assertThrows(ProfessionalDocumentConflictException.class,
                    () -> service.updateProfessional(PROFESSIONAL_ID, dto));

            verify(repository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("activateProfessional e inactivateProfessional")
    class StatusTests {

        @Test
        @DisplayName("Deve ativar profissional alterando ativo para true")
        void shouldActivateProfessional() {
            HealthProfessional professional = createExistingProfessional();
            professional.setAtivo(false);
            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(professional));

            service.activateProfessional(PROFESSIONAL_ID);

            assertTrue(professional.getAtivo());
        }

        @Test
        @DisplayName("Deve lançar HealthProfessionalNotFoundException ao ativar profissional inexistente")
        void shouldThrowWhenActivatingNonExistentProfessional() {
            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.empty());

            assertThrows(HealthProfessionalNotFoundException.class,
                    () -> service.activateProfessional(PROFESSIONAL_ID));
        }

        @Test
        @DisplayName("Deve inativar profissional alterando ativo para false")
        void shouldInactivateProfessional() {
            HealthProfessional professional = createExistingProfessional();
            professional.setAtivo(true);
            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(professional));

            service.inactivateProfessional(PROFESSIONAL_ID);

            assertFalse(professional.getAtivo());
        }

        @Test
        @DisplayName("Deve lançar HealthProfessionalNotFoundException ao inativar profissional inexistente")
        void shouldThrowWhenInactivatingNonExistentProfessional() {
            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.empty());

            assertThrows(HealthProfessionalNotFoundException.class,
                    () -> service.inactivateProfessional(PROFESSIONAL_ID));
        }
    }

    @Nested
    @DisplayName("uploadProfessionalPhoto e findAllProfessionals")
    class PhotoAndListingTests {

        @Test
        @DisplayName("Deve gerar URL da foto na listagem a partir dos metadados persistidos sem listar documentos")
        void findAllProfessionals_generatesPhotoUrlFromPersistedMetadataWithoutListingDocuments() throws Exception {
            UUID professionalId = UUID.randomUUID();
            UUID photoId = UUID.randomUUID();
            HealthProfessional professional = new HealthProfessional(null, null, null);
            professional.setId(professionalId);
            professional.setProfilePhotoMetadata(photoId.toString(), "DOCUMENTO_PROFESSIONAL/2026/FOTO/" + photoId, Year.of(2026));
            HealthProfessionalResponseDTO response = response(photoId.toString());

            when(repository.findAll((Pageable) any())).thenReturn(new PageImpl<>(List.of(professional), PageRequest.of(0, 10), 1));
            when(mapper.toResponseDTO(professional)).thenReturn(response);
            DocumentDTO photo = new DocumentDTO(photoId, professional.getProfilePhotoName(), DocumentCategory.PROFESSIONAL,
                    DocumentType.PHOTO, professionalId.toString(), Year.of(2026));
            when(documentService.generatePresignedUrl(eq(photo), any(Duration.class))).thenReturn(
                    new DocumentWithUrlResponseDTO(
                            photoId, photo.name(), photo.category(), photo.type(), photo.owner(), photo.year(), "https://minio/photo"));

            HealthProfessionalResponseDTO result = service.findAllProfessionals(null, PageRequest.of(0, 10)).getContent().getFirst();

            assertEquals(photoId.toString(), result.profilePhoto());
            assertEquals("https://minio/photo", result.profilePhotoUrl());
            verify(documentService, never()).listDocuments(any());
        }

        @Test
        @DisplayName("Deve retornar URL nula na listagem quando profissional não possuir metadados de foto")
        void findAllProfessionals_returnsNullUrlWhenProfessionalHasNoPhotoMetadata() throws Exception {
            HealthProfessional professional = new HealthProfessional(null, null, null);
            professional.setId(UUID.randomUUID());
            HealthProfessionalResponseDTO response = response(null);
            when(repository.findAll((Pageable) any())).thenReturn(new PageImpl<>(List.of(professional)));
            when(mapper.toResponseDTO(professional)).thenReturn(response);

            HealthProfessionalResponseDTO result = service.findAllProfessionals(null, PageRequest.of(0, 10)).getContent().getFirst();

            assertNull(result.profilePhotoUrl());
            verify(documentService, never()).generatePresignedUrl(any(), any());
            verify(documentService, never()).listDocuments(any());
        }

        @Test
        @DisplayName("Deve persistir novos metadados da foto somente após o upload ser concluído")
        void uploadProfessionalPhoto_persistsDocumentMetadataOnlyAfterUploadSucceeds() throws Exception {
            UUID professionalId = UUID.randomUUID();
            UUID photoId = UUID.randomUUID();
            HealthProfessional professional = new HealthProfessional(null, null, null);
            professional.setId(professionalId);
            professional.setProfilePhotoMetadata(UUID.randomUUID().toString(), "foto-antiga.jpg", Year.of(2025));
            DocumentDTO storedPhoto = new DocumentDTO(photoId, "DOCUMENTO_PROFESSIONAL/2026/FOTO/" + photoId,
                    DocumentCategory.PROFESSIONAL, DocumentType.PHOTO, professionalId.toString(), Year.of(2026));
            when(repository.findById(professionalId)).thenReturn(Optional.of(professional));
            when(documentService.putDocument(any())).thenReturn(storedPhoto);

            service.uploadProfessionalPhoto(professionalId,
                    new MockMultipartFile("file", "photo.jpg", MediaType.IMAGE_JPEG_VALUE, "image".getBytes()));

            assertEquals(photoId.toString(), professional.getProfilePhoto());
            assertEquals(storedPhoto.name(), professional.getProfilePhotoName());
            assertEquals(2026, professional.getProfilePhotoYear());
            verify(repository).save(professional);
        }

        @Test
        @DisplayName("Deve lançar HealthProfessionalNotFoundException ao enviar foto para profissional inexistente")
        void shouldThrowNotFoundWhenUploadingPhotoForNonExistentProfessional() {
            MockMultipartFile file = new MockMultipartFile(
                    "file", "photo.jpg", MediaType.IMAGE_JPEG_VALUE, "image".getBytes());
            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.empty());

            assertThrows(HealthProfessionalNotFoundException.class,
                    () -> service.uploadProfessionalPhoto(PROFESSIONAL_ID, file));

            verify(repository, never()).save(any());
        }

        @Test
        @DisplayName("Deve lançar RuntimeException quando ocorrer erro ao salvar foto no serviço de documentos")
        void shouldThrowRuntimeExceptionWhenPhotoUploadFails() throws Exception {
            HealthProfessional professional = createExistingProfessional();
            MockMultipartFile file = new MockMultipartFile(
                    "file", "photo.jpg", MediaType.IMAGE_JPEG_VALUE, "image".getBytes());

            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(professional));
            when(documentService.putDocument(any())).thenThrow(new IOException("Falha no MinIO"));

            RuntimeException ex = assertThrows(RuntimeException.class,
                    () -> service.uploadProfessionalPhoto(PROFESSIONAL_ID, file));

            assertEquals("Erro ao salvar foto", ex.getMessage());
            verify(repository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("getAvailableTimes")
    class GetAvailableTimesTests {

        @Test
        @DisplayName("Deve lançar HealthProfessionalNotFoundException quando profissional não existir")
        void shouldThrowNotFoundWhenProfessionalDoesNotExist() {
            LocalDate date = LocalDate.of(2026, 3, 3);
            when(repository.findOccupiedHours(PROFESSIONAL_ID, date)).thenReturn(List.of());
            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.empty());

            assertThrows(HealthProfessionalNotFoundException.class,
                    () -> service.getAvailableTimes(PROFESSIONAL_ID, date));
        }

        @Test
        @DisplayName("Deve retornar lista vazia no sábado e no domingo")
        void shouldReturnEmptyListOnSaturdayAndSunday() {
            HealthProfessional professional = createExistingProfessional();
            for (Day day : Day.values()) {
                professional.addAvailability(new Availability(day, Shift.MANHA, professional));
                professional.addAvailability(new Availability(day, Shift.TARDE, professional));
            }
            LocalDate saturday = LocalDate.of(2026, 3, 7);
            LocalDate sunday = LocalDate.of(2026, 3, 8);

            when(repository.findOccupiedHours(PROFESSIONAL_ID, saturday)).thenReturn(List.of());
            when(repository.findOccupiedHours(PROFESSIONAL_ID, sunday)).thenReturn(List.of());
            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(professional));

            assertEquals(List.of(), service.getAvailableTimes(PROFESSIONAL_ID, saturday));
            assertEquals(List.of(), service.getAvailableTimes(PROFESSIONAL_ID, sunday));
        }

        @Test
        @DisplayName("Deve retornar apenas horários das 8h às 11h30 quando profissional atender só pela manhã")
        void shouldReturnOnlyMorningSlotsWhenAvailableOnlyInMorning() {
            HealthProfessional professional = createExistingProfessional();
            professional.addAvailability(new Availability(Day.TERCA, Shift.MANHA, professional));
            LocalDate tuesday = LocalDate.of(2026, 3, 3);

            when(repository.findOccupiedHours(PROFESSIONAL_ID, tuesday)).thenReturn(List.of());
            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(professional));

            List<LocalTime> result = service.getAvailableTimes(PROFESSIONAL_ID, tuesday);

            assertEquals(List.of(
                    LocalTime.of(8, 0), LocalTime.of(8, 30),
                    LocalTime.of(9, 0), LocalTime.of(9, 30),
                    LocalTime.of(10, 0), LocalTime.of(10, 30),
                    LocalTime.of(11, 0), LocalTime.of(11, 30)
            ), result);
        }

        @Test
        @DisplayName("Deve retornar apenas horários das 13h às 16h30 quando profissional atender só à tarde")
        void shouldReturnOnlyAfternoonSlotsWhenAvailableOnlyInAfternoon() {
            HealthProfessional professional = createExistingProfessional();
            professional.addAvailability(new Availability(Day.QUARTA, Shift.TARDE, professional));
            LocalDate wednesday = LocalDate.of(2026, 3, 4);

            when(repository.findOccupiedHours(PROFESSIONAL_ID, wednesday)).thenReturn(List.of());
            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(professional));

            List<LocalTime> result = service.getAvailableTimes(PROFESSIONAL_ID, wednesday);

            assertEquals(List.of(
                    LocalTime.of(13, 0), LocalTime.of(13, 30),
                    LocalTime.of(14, 0), LocalTime.of(14, 30),
                    LocalTime.of(15, 0), LocalTime.of(15, 30),
                    LocalTime.of(16, 0), LocalTime.of(16, 30)
            ), result);
        }

        @Test
        @DisplayName("Deve retornar horários da manhã e da tarde quando profissional atender nos dois turnos")
        void shouldReturnBothShiftsSlotsWhenAvailableMorningAndAfternoon() {
            HealthProfessional professional = createExistingProfessional();
            professional.addAvailability(new Availability(Day.QUINTA, Shift.MANHA, professional));
            professional.addAvailability(new Availability(Day.QUINTA, Shift.TARDE, professional));
            LocalDate thursday = LocalDate.of(2026, 3, 5);

            when(repository.findOccupiedHours(PROFESSIONAL_ID, thursday)).thenReturn(List.of());
            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(professional));

            List<LocalTime> result = service.getAvailableTimes(PROFESSIONAL_ID, thursday);

            assertEquals(List.of(
                    LocalTime.of(8, 0), LocalTime.of(8, 30),
                    LocalTime.of(9, 0), LocalTime.of(9, 30),
                    LocalTime.of(10, 0), LocalTime.of(10, 30),
                    LocalTime.of(11, 0), LocalTime.of(11, 30),
                    LocalTime.of(13, 0), LocalTime.of(13, 30),
                    LocalTime.of(14, 0), LocalTime.of(14, 30),
                    LocalTime.of(15, 0), LocalTime.of(15, 30),
                    LocalTime.of(16, 0), LocalTime.of(16, 30)
            ), result);
        }

        @Test
        @DisplayName("Deve excluir os horários já ocupados da lista retornada")
        void shouldExcludeOccupiedHours() {
            HealthProfessional professional = createExistingProfessional();
            professional.addAvailability(new Availability(Day.SEXTA, Shift.MANHA, professional));
            LocalDate friday = LocalDate.of(2026, 3, 6);
            List<LocalTime> occupied = List.of(LocalTime.of(8, 30), LocalTime.of(10, 0), LocalTime.of(11, 30));

            when(repository.findOccupiedHours(PROFESSIONAL_ID, friday)).thenReturn(occupied);
            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(professional));

            List<LocalTime> result = service.getAvailableTimes(PROFESSIONAL_ID, friday);

            assertEquals(List.of(
                    LocalTime.of(8, 0),
                    LocalTime.of(9, 0), LocalTime.of(9, 30),
                    LocalTime.of(10, 30), LocalTime.of(11, 0)
            ), result);
        }

        @Test
        @DisplayName("Deve excluir horários passados no dia atual usando o Clock injetado além dos horários ocupados")
        void shouldExcludePastSlotsOnTodayUsingInjectedClock() {
            HealthProfessional professional = createExistingProfessional();
            professional.addAvailability(new Availability(Day.SEGUNDA, Shift.MANHA, professional));
            professional.addAvailability(new Availability(Day.SEGUNDA, Shift.TARDE, professional));
            List<LocalTime> occupied = List.of(LocalTime.of(14, 0));

            when(repository.findOccupiedHours(PROFESSIONAL_ID, FIXED_TODAY)).thenReturn(occupied);
            when(repository.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(professional));

            // Clock fixo em 02/03/2026 às 10:15 -> exclui 08:00..10:00 (passados) e 14:00 (ocupado)
            List<LocalTime> result = service.getAvailableTimes(PROFESSIONAL_ID, FIXED_TODAY);

            assertEquals(List.of(
                    LocalTime.of(10, 30), LocalTime.of(11, 0), LocalTime.of(11, 30),
                    LocalTime.of(13, 0), LocalTime.of(13, 30),
                    LocalTime.of(14, 30), LocalTime.of(15, 0), LocalTime.of(15, 30),
                    LocalTime.of(16, 0), LocalTime.of(16, 30)
            ), result);
        }
    }
}
