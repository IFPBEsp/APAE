package br.org.apae.api.patient.application.internal;

import br.org.apae.api.common.dto.patient.request.annualregistry.CreateAnnualRegistryDTO;
import br.org.apae.api.common.dto.patient.request.annualregistry.ReplaceAnnualRegistryDTO;
import br.org.apae.api.common.dto.patient.request.annualregistry.UpdateAnnualRegistryDTO;
import br.org.apae.api.common.dto.patient.request.disorder.CreateDisorderDTO;
import br.org.apae.api.common.dto.patient.request.vaccine.CreateVaccineDTO;
import br.org.apae.api.common.dto.patient.response.annualregistry.AnnualRegistryResponseDTO;
import br.org.apae.api.common.dto.patient.response.disorder.DisorderResponseDTO;
import br.org.apae.api.common.dto.patient.response.vaccine.VaccineResponseDTO;
import br.org.apae.api.common.dto.servicearea.request.CreateServiceAreaDTO;
import br.org.apae.api.common.dto.servicearea.response.ServiceAreaResponseDTO;
import br.org.apae.api.patient.application.interfaces.DisorderApplicationService;
import br.org.apae.api.patient.application.interfaces.VaccineApplicationService;
import br.org.apae.api.patient.application.mappers.AnnualRegistryMapper;
import br.org.apae.api.patient.domain.exceptions.AnnualRegistryConflictException;
import br.org.apae.api.patient.domain.exceptions.DisorderMismatchException;
import br.org.apae.api.patient.domain.exceptions.PatientNotFoundException;
import br.org.apae.api.patient.domain.exceptions.RegistryNotFoundException;
import br.org.apae.api.patient.domain.exceptions.RegistryOwnershipException;
import br.org.apae.api.patient.domain.exceptions.VaccineMismatchException;
import br.org.apae.api.patient.domain.model.AnnualRegistry;
import br.org.apae.api.patient.domain.model.Disorder;
import br.org.apae.api.patient.domain.model.Vaccine;
import br.org.apae.api.patient.domain.repository.AnnualRegistryRepository;
import br.org.apae.api.professional.domain.exceptions.ServiceAreaNotFoundException;
import br.org.apae.api.servicearea.application.interfaces.ServiceAreaApplicationService;
import br.org.apae.api.servicearea.domain.model.ServiceArea;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Year;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("patient")
@Tag("unit")
class AnnualRegistryApplicationServiceImplTest {

    private static final Year REGISTRY_YEAR = Year.of(2025);
    private static final Year NEXT_YEAR = REGISTRY_YEAR.plusYears(1);
    private static final Set<CreateDisorderDTO> DISORDER_INPUTS = Set.of(
            new CreateDisorderDTO("TEA"), new CreateDisorderDTO("TDAH")
    );
    private static final Set<CreateServiceAreaDTO> AREA_INPUTS = Set.of(
            new CreateServiceAreaDTO("Psicologia"), new CreateServiceAreaDTO("Fisioterapia")
    );
    private static final Set<CreateVaccineDTO> VACCINE_INPUTS = Set.of(new CreateVaccineDTO("BCG"));

    private final UUID patientId = UUID.randomUUID();
    private final UUID registryId = UUID.randomUUID();
    private final DisorderResponseDTO autism = new DisorderResponseDTO(UUID.randomUUID(), "TEA", false);
    private final Set<DisorderResponseDTO> disorders = Set.of(
            autism, new DisorderResponseDTO(UUID.randomUUID(), "TDAH", false)
    );
    private final ServiceAreaResponseDTO psychology = new ServiceAreaResponseDTO(1, "Psicologia");
    private final Set<ServiceAreaResponseDTO> serviceAreas = Set.of(
            psychology, new ServiceAreaResponseDTO(2, "Fisioterapia")
    );
    private final CreateAnnualRegistryDTO createDto = new CreateAnnualRegistryDTO(
            "Sim", null, null, null, null, REGISTRY_YEAR, DISORDER_INPUTS, AREA_INPUTS, VACCINE_INPUTS
    );
    private final ReplaceAnnualRegistryDTO replaceDto = new ReplaceAnnualRegistryDTO(
            "Não", null, null, null, null, DISORDER_INPUTS, AREA_INPUTS, VACCINE_INPUTS
    );
    private final UpdateAnnualRegistryDTO updateDto = new UpdateAnnualRegistryDTO(null, null, null, NEXT_YEAR, Set.of());

    @Mock
    private AnnualRegistryRepository annualRegistryRepository;

    @Mock
    private AnnualRegistryMapper annualRegistryMapper;

    @Mock
    private DisorderApplicationService disorderService;

    @Mock
    private PatientDomainService patientDomainService;

    @Mock
    private ServiceAreaApplicationService serviceAreaService;

    @Mock
    private VaccineApplicationService vaccineService;

    @InjectMocks
    private AnnualRegistryApplicationServiceImpl annualRegistryService;

    @Test
    @DisplayName("Deve criar registro anual repassando vacinas e alergias")
    void shouldCreateRegistryWithVaccinesAndAllergies() {
        UUID patientId = UUID.randomUUID();
        UUID registryId = UUID.randomUUID();
        UUID vaccineId = UUID.randomUUID();
        UUID disorderId = UUID.randomUUID();

        Set<CreateDisorderDTO> disorderInputs = Set.of(new CreateDisorderDTO("TEA"));
        Set<CreateServiceAreaDTO> areaInputs = Set.of(new CreateServiceAreaDTO("Psicologia"));
        Set<CreateVaccineDTO> vaccineInputs = Set.of(new CreateVaccineDTO("BCG"));

        CreateAnnualRegistryDTO dto = new CreateAnnualRegistryDTO(
                "Sim", "Asma", "Lactose", "Nenhum", new BigDecimal("2000.00"),
                Year.of(2025), disorderInputs, areaInputs, vaccineInputs
        );

        Set<DisorderResponseDTO> disorderDtos = Set.of(new DisorderResponseDTO(disorderId, "TEA", false));
        Set<ServiceAreaResponseDTO> areaDtos = Set.of(new ServiceAreaResponseDTO(1, "Psicologia"));
        Set<VaccineResponseDTO> vaccineDtos = Set.of(new VaccineResponseDTO(vaccineId, "BCG", false));

        AnnualRegistry entity = new AnnualRegistry(
                registryId, "Sim", "Asma", "Lactose", "Nenhum", new BigDecimal("2000.00"),
                2025, patientId,
                Set.of(new Disorder(disorderId, "TEA")),
                Set.of(new ServiceArea(1, "Psicologia")),
                Set.of(new Vaccine(vaccineId, "BCG"))
        );
        AnnualRegistryResponseDTO expectedResponse = new AnnualRegistryResponseDTO(
                entity, disorderDtos, areaDtos, vaccineDtos
        );

        when(annualRegistryRepository.findByPatientIdAndYear(patientId, 2025)).thenReturn(Optional.empty());
        when(disorderService.findDisorders(disorderInputs)).thenReturn(disorderDtos);
        when(serviceAreaService.findServiceAreas(areaInputs)).thenReturn(areaDtos);
        when(vaccineService.findVaccines(vaccineInputs)).thenReturn(vaccineDtos);
        when(annualRegistryMapper.toEntity(dto, disorderDtos, areaDtos, vaccineDtos, patientId)).thenReturn(entity);
        when(annualRegistryRepository.save(entity)).thenReturn(entity);
        when(annualRegistryMapper.toResponseDTO(entity)).thenReturn(expectedResponse);

        AnnualRegistryResponseDTO response = annualRegistryService.createRegistry(dto, patientId);

        assertEquals(expectedResponse, response);
        assertEquals("Lactose", response.allergies());
        assertEquals(vaccineDtos, response.vaccines());
        verify(vaccineService).findVaccines(vaccineInputs);
        verify(annualRegistryRepository).save(entity);
    }

    @Test
    @DisplayName("Deve substituir vacinas e alergias apenas do registro anual alvo")
    void shouldReplaceRegistryUpdatingOnlyTargetYearVaccinesAndAllergies() {
        UUID patientId = UUID.randomUUID();
        UUID registryId = UUID.randomUUID();
        UUID vaccineId = UUID.randomUUID();
        UUID disorderId = UUID.randomUUID();

        Set<CreateDisorderDTO> disorderInputs = Set.of(new CreateDisorderDTO("TEA"));
        Set<CreateServiceAreaDTO> areaInputs = Set.of(new CreateServiceAreaDTO("Fisioterapia"));
        Set<CreateVaccineDTO> vaccineInputs = Set.of(new CreateVaccineDTO("Poliomielite"));

        ReplaceAnnualRegistryDTO dto = new ReplaceAnnualRegistryDTO(
                "Não", "Nenhuma", "Poeira", new BigDecimal("2500.00"),
                "Nenhum", disorderInputs, areaInputs, vaccineInputs
        );

        AnnualRegistry existing = new AnnualRegistry(
                registryId, "Sim", "Asma", "Lactose", "Antigo", new BigDecimal("1800.00"),
                2024, patientId, Set.of(), Set.of(), Set.of(new Vaccine(UUID.randomUUID(), "BCG"))
        );

        Set<DisorderResponseDTO> disorderDtos = Set.of(new DisorderResponseDTO(disorderId, "TEA", false));
        Set<ServiceAreaResponseDTO> areaDtos = Set.of(new ServiceAreaResponseDTO(1, "Fisioterapia"));
        Set<VaccineResponseDTO> vaccineDtos = Set.of(new VaccineResponseDTO(vaccineId, "Poliomielite", false));

        AnnualRegistry replaced = new AnnualRegistry(
                registryId, "Não", "Nenhuma", "Poeira", "Nenhum", new BigDecimal("2500.00"),
                2024, patientId, Set.of(new Disorder(disorderId, "TEA")), Set.of(new ServiceArea(1, "Fisioterapia")),
                Set.of(new Vaccine(vaccineId, "Poliomielite"))
        );
        AnnualRegistryResponseDTO expectedResponse = new AnnualRegistryResponseDTO(
                replaced, disorderDtos, areaDtos, vaccineDtos
        );

        when(annualRegistryRepository.findById(registryId)).thenReturn(Optional.of(existing));
        when(disorderService.findDisorders(disorderInputs)).thenReturn(disorderDtos);
        when(serviceAreaService.findServiceAreas(areaInputs)).thenReturn(areaDtos);
        when(vaccineService.findVaccines(vaccineInputs)).thenReturn(vaccineDtos);
        when(annualRegistryMapper.replaceEntityFromDto(existing, dto, disorderDtos, areaDtos, vaccineDtos))
                .thenReturn(replaced);
        when(annualRegistryRepository.save(same(replaced))).thenReturn(replaced);
        when(annualRegistryMapper.toResponseDTO(same(replaced))).thenReturn(expectedResponse);

        AnnualRegistryResponseDTO response = annualRegistryService.replaceRegistry(patientId, registryId, dto);

        assertEquals(expectedResponse, response);
        assertEquals(existing.getYear(), response.year());
        assertEquals("Poeira", response.allergies());
        assertEquals(vaccineDtos, response.vaccines());
        verify(vaccineService).findVaccines(vaccineInputs);
        verify(annualRegistryRepository).save(same(replaced));
    }

    @Test
    @DisplayName("Deve propagar VaccineMismatchException quando vacina informada não existir")
    void shouldPropagateVaccineMismatchExceptionWhenVaccineDoesNotExist() {
        UUID patientId = UUID.randomUUID();
        Set<CreateDisorderDTO> disorderInputs = Set.of();
        Set<CreateServiceAreaDTO> areaInputs = Set.of(new CreateServiceAreaDTO("Psicologia"));
        Set<CreateVaccineDTO> vaccineInputs = Set.of(new CreateVaccineDTO("Vacina Inexistente"));

        CreateAnnualRegistryDTO dto = new CreateAnnualRegistryDTO(
                "Sim", "Nenhuma", "Poeira", null, new BigDecimal("2000.00"),
                Year.of(2025), disorderInputs, areaInputs, vaccineInputs
        );

        when(annualRegistryRepository.findByPatientIdAndYear(patientId, 2025)).thenReturn(Optional.empty());
        when(disorderService.findDisorders(disorderInputs)).thenReturn(Set.of());
        when(serviceAreaService.findServiceAreas(areaInputs))
                .thenReturn(Set.of(new ServiceAreaResponseDTO(1, "Psicologia")));
        when(vaccineService.findVaccines(vaccineInputs)).thenThrow(new VaccineMismatchException());

        assertThrows(VaccineMismatchException.class, () -> annualRegistryService.createRegistry(dto, patientId));
        verifyNoInteractions(annualRegistryMapper);
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a criação quando o paciente não existe")
    void shouldRejectCreationWhenPatientDoesNotExist() {
        when(patientDomainService.getByIdOrThrow(patientId)).thenThrow(new PatientNotFoundException());

        assertThrows(PatientNotFoundException.class, () -> annualRegistryService.createRegistry(createDto, patientId));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a criação quando o paciente já tem registro no mesmo ano")
    void shouldRejectCreationWhenYearAlreadyHasRegistry() {
        AnnualRegistry existing = registry(registryId, patientId, REGISTRY_YEAR);
        when(annualRegistryRepository.findByPatientIdAndYear(patientId, REGISTRY_YEAR.getValue()))
                .thenReturn(Optional.of(existing));

        assertThrows(AnnualRegistryConflictException.class,
                () -> annualRegistryService.createRegistry(createDto, patientId));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a criação quando apenas parte dos transtornos existe")
    void shouldRejectCreationWhenADisorderDoesNotExist() {
        when(annualRegistryRepository.findByPatientIdAndYear(patientId, REGISTRY_YEAR.getValue()))
                .thenReturn(Optional.empty());
        when(disorderService.findDisorders(DISORDER_INPUTS)).thenReturn(Set.of(autism));

        assertThrows(DisorderMismatchException.class, () -> annualRegistryService.createRegistry(createDto, patientId));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a criação quando apenas parte das áreas de atendimento existe")
    void shouldRejectCreationWhenAServiceAreaDoesNotExist() {
        when(annualRegistryRepository.findByPatientIdAndYear(patientId, REGISTRY_YEAR.getValue()))
                .thenReturn(Optional.empty());
        when(disorderService.findDisorders(DISORDER_INPUTS)).thenReturn(disorders);
        when(serviceAreaService.findServiceAreas(AREA_INPUTS)).thenReturn(Set.of(psychology));

        assertThrows(ServiceAreaNotFoundException.class,
                () -> annualRegistryService.createRegistry(createDto, patientId));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve retornar o registro do paciente para o ano solicitado")
    void shouldFindRegistryByPatientAndYear() {
        AnnualRegistry existing = registry(registryId, patientId, REGISTRY_YEAR);
        AnnualRegistryResponseDTO expectedResponse = new AnnualRegistryResponseDTO(existing, Set.of(), Set.of(), Set.of());
        when(annualRegistryRepository.findByPatientIdAndYear(patientId, REGISTRY_YEAR.getValue()))
                .thenReturn(Optional.of(existing));
        when(annualRegistryMapper.toResponseDTO(existing)).thenReturn(expectedResponse);

        AnnualRegistryResponseDTO response = annualRegistryService.findRegistryByPatientAndYear(patientId, REGISTRY_YEAR);

        assertEquals(expectedResponse, response);
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a busca quando o paciente não existe")
    void shouldRejectLookupWhenPatientDoesNotExist() {
        when(patientDomainService.getByIdOrThrow(patientId)).thenThrow(new PatientNotFoundException());

        assertThrows(PatientNotFoundException.class,
                () -> annualRegistryService.findRegistryByPatientAndYear(patientId, REGISTRY_YEAR));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve lançar exceção quando o paciente não tem registro no ano solicitado")
    void shouldThrowWhenRegistryDoesNotExistForPatientAndYear() {
        when(annualRegistryRepository.findByPatientIdAndYear(patientId, REGISTRY_YEAR.getValue()))
                .thenReturn(Optional.empty());

        assertThrows(RegistryNotFoundException.class,
                () -> annualRegistryService.findRegistryByPatientAndYear(patientId, REGISTRY_YEAR));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve salvar e retornar o registro atualizado para um ano livre")
    void shouldUpdateRegistryToAnAvailableYear() {
        AnnualRegistry existing = registry(registryId, patientId, REGISTRY_YEAR);
        AnnualRegistry updated = registry(registryId, patientId, NEXT_YEAR);
        AnnualRegistry saved = registry(registryId, patientId, NEXT_YEAR);
        AnnualRegistryResponseDTO expectedResponse = new AnnualRegistryResponseDTO(saved, Set.of(), Set.of(), Set.of());
        when(annualRegistryRepository.findById(registryId)).thenReturn(Optional.of(existing));
        when(annualRegistryRepository.findByPatientIdAndYear(patientId, NEXT_YEAR.getValue()))
                .thenReturn(Optional.empty());
        when(annualRegistryMapper.updateEntityFromDto(existing, updateDto)).thenReturn(updated);
        when(annualRegistryRepository.save(same(updated))).thenReturn(saved);
        when(annualRegistryMapper.toResponseDTO(same(saved))).thenReturn(expectedResponse);

        AnnualRegistryResponseDTO response = annualRegistryService.updateRegistry(patientId, registryId, updateDto);

        assertEquals(expectedResponse, response);
        verify(annualRegistryRepository).save(same(updated));
    }

    @Test
    @DisplayName("Deve aceitar a atualização quando o ano pertence ao próprio registro")
    void shouldUpdateRegistryWithoutChangingItsYear() {
        AnnualRegistry existing = registry(registryId, patientId, REGISTRY_YEAR);
        UpdateAnnualRegistryDTO sameYearDto = new UpdateAnnualRegistryDTO(null, null, null, REGISTRY_YEAR, Set.of());
        AnnualRegistryResponseDTO expectedResponse = new AnnualRegistryResponseDTO(existing, Set.of(), Set.of(), Set.of());
        when(annualRegistryRepository.findById(registryId)).thenReturn(Optional.of(existing));
        when(annualRegistryRepository.findByPatientIdAndYear(patientId, REGISTRY_YEAR.getValue()))
                .thenReturn(Optional.of(existing));
        when(annualRegistryMapper.updateEntityFromDto(existing, sameYearDto)).thenReturn(existing);
        when(annualRegistryRepository.save(existing)).thenReturn(existing);
        when(annualRegistryMapper.toResponseDTO(existing)).thenReturn(expectedResponse);

        AnnualRegistryResponseDTO response = annualRegistryService.updateRegistry(patientId, registryId, sameYearDto);

        assertEquals(expectedResponse, response);
        verify(annualRegistryRepository).save(existing);
    }

    @Test
    @DisplayName("Deve recusar a atualização quando o paciente não existe")
    void shouldRejectUpdateWhenPatientDoesNotExist() {
        when(patientDomainService.getByIdOrThrow(patientId)).thenThrow(new PatientNotFoundException());

        assertThrows(PatientNotFoundException.class,
                () -> annualRegistryService.updateRegistry(patientId, registryId, updateDto));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a atualização quando o registro não existe")
    void shouldRejectUpdateWhenRegistryDoesNotExist() {
        when(annualRegistryRepository.findById(registryId)).thenReturn(Optional.empty());

        assertThrows(RegistryNotFoundException.class,
                () -> annualRegistryService.updateRegistry(patientId, registryId, updateDto));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a atualização de um registro de outro paciente")
    void shouldRejectUpdateWhenRegistryBelongsToAnotherPatient() {
        AnnualRegistry existing = registry(registryId, UUID.randomUUID(), REGISTRY_YEAR);
        when(annualRegistryRepository.findById(registryId)).thenReturn(Optional.of(existing));

        assertThrows(RegistryOwnershipException.class,
                () -> annualRegistryService.updateRegistry(patientId, registryId, updateDto));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a troca para um ano com outro registro do mesmo paciente")
    void shouldRejectUpdateWhenTargetYearAlreadyHasAnotherRegistry() {
        AnnualRegistry existing = registry(registryId, patientId, REGISTRY_YEAR);
        AnnualRegistry conflicting = registry(UUID.randomUUID(), patientId, NEXT_YEAR);
        when(annualRegistryRepository.findById(registryId)).thenReturn(Optional.of(existing));
        when(annualRegistryRepository.findByPatientIdAndYear(patientId, NEXT_YEAR.getValue()))
                .thenReturn(Optional.of(conflicting));

        assertThrows(AnnualRegistryConflictException.class,
                () -> annualRegistryService.updateRegistry(patientId, registryId, updateDto));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a substituição quando o paciente não existe")
    void shouldRejectReplacementWhenPatientDoesNotExist() {
        when(patientDomainService.getByIdOrThrow(patientId)).thenThrow(new PatientNotFoundException());

        assertThrows(PatientNotFoundException.class,
                () -> annualRegistryService.replaceRegistry(patientId, registryId, replaceDto));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a substituição quando o registro não existe")
    void shouldRejectReplacementWhenRegistryDoesNotExist() {
        when(annualRegistryRepository.findById(registryId)).thenReturn(Optional.empty());

        assertThrows(RegistryNotFoundException.class,
                () -> annualRegistryService.replaceRegistry(patientId, registryId, replaceDto));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a substituição de um registro de outro paciente")
    void shouldRejectReplacementWhenRegistryBelongsToAnotherPatient() {
        AnnualRegistry existing = registry(registryId, UUID.randomUUID(), REGISTRY_YEAR);
        when(annualRegistryRepository.findById(registryId)).thenReturn(Optional.of(existing));

        assertThrows(RegistryOwnershipException.class,
                () -> annualRegistryService.replaceRegistry(patientId, registryId, replaceDto));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a substituição quando apenas parte dos transtornos existe")
    void shouldRejectReplacementWhenADisorderDoesNotExist() {
        AnnualRegistry existing = registry(registryId, patientId, REGISTRY_YEAR);
        when(annualRegistryRepository.findById(registryId)).thenReturn(Optional.of(existing));
        when(disorderService.findDisorders(DISORDER_INPUTS)).thenReturn(Set.of(autism));

        assertThrows(DisorderMismatchException.class,
                () -> annualRegistryService.replaceRegistry(patientId, registryId, replaceDto));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a substituição quando apenas parte das áreas de atendimento existe")
    void shouldRejectReplacementWhenAServiceAreaDoesNotExist() {
        AnnualRegistry existing = registry(registryId, patientId, REGISTRY_YEAR);
        when(annualRegistryRepository.findById(registryId)).thenReturn(Optional.of(existing));
        when(disorderService.findDisorders(DISORDER_INPUTS)).thenReturn(disorders);
        when(serviceAreaService.findServiceAreas(AREA_INPUTS)).thenReturn(Set.of(psychology));

        assertThrows(ServiceAreaNotFoundException.class,
                () -> annualRegistryService.replaceRegistry(patientId, registryId, replaceDto));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a substituição quando a vacina informada não existe")
    void shouldRejectReplacementWhenAVaccineDoesNotExist() {
        AnnualRegistry existing = registry(registryId, patientId, REGISTRY_YEAR);
        when(annualRegistryRepository.findById(registryId)).thenReturn(Optional.of(existing));
        when(disorderService.findDisorders(DISORDER_INPUTS)).thenReturn(disorders);
        when(serviceAreaService.findServiceAreas(AREA_INPUTS)).thenReturn(serviceAreas);
        when(vaccineService.findVaccines(VACCINE_INPUTS)).thenThrow(new VaccineMismatchException());

        assertThrows(VaccineMismatchException.class,
                () -> annualRegistryService.replaceRegistry(patientId, registryId, replaceDto));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve excluir o registro pertencente ao paciente")
    void shouldDeleteRegistryOwnedByPatient() {
        AnnualRegistry existing = registry(registryId, patientId, REGISTRY_YEAR);
        when(annualRegistryRepository.findById(registryId)).thenReturn(Optional.of(existing));

        annualRegistryService.deleteRegistry(patientId, registryId);

        verify(annualRegistryRepository).delete(same(existing));
    }

    @Test
    @DisplayName("Deve recusar a exclusão quando o paciente não existe")
    void shouldRejectDeletionWhenPatientDoesNotExist() {
        when(patientDomainService.getByIdOrThrow(patientId)).thenThrow(new PatientNotFoundException());

        assertThrows(PatientNotFoundException.class, () -> annualRegistryService.deleteRegistry(patientId, registryId));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a exclusão quando o registro não existe")
    void shouldRejectDeletionWhenRegistryDoesNotExist() {
        when(annualRegistryRepository.findById(registryId)).thenReturn(Optional.empty());

        assertThrows(RegistryNotFoundException.class, () -> annualRegistryService.deleteRegistry(patientId, registryId));
        verifyRegistryWasNotWritten();
    }

    @Test
    @DisplayName("Deve recusar a exclusão de um registro de outro paciente")
    void shouldRejectDeletionWhenRegistryBelongsToAnotherPatient() {
        AnnualRegistry existing = registry(registryId, UUID.randomUUID(), REGISTRY_YEAR);
        when(annualRegistryRepository.findById(registryId)).thenReturn(Optional.of(existing));

        assertThrows(RegistryOwnershipException.class, () -> annualRegistryService.deleteRegistry(patientId, registryId));
        verifyRegistryWasNotWritten();
    }

    private AnnualRegistry registry(UUID id, UUID ownerId, Year year) {
        return new AnnualRegistry(id, "Sim", null, null, null, year.getValue(), ownerId, Set.of(), Set.of());
    }

    private void verifyRegistryWasNotWritten() {
        verify(annualRegistryRepository, never()).save(any());
        verify(annualRegistryRepository, never()).delete(any());
        verify(annualRegistryRepository, never()).deleteById(any());
    }
}
