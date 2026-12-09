package br.org.apae.api.patient.application.mappers;

import br.org.apae.api.address.application.mapper.AddressMapper;
import br.org.apae.api.address.domain.model.Address;
import br.org.apae.api.common.dto.address.CreateAddressDTO;
import br.org.apae.api.common.dto.patient.request.guardian.UpdateGuardianDTO;
import br.org.apae.api.common.dto.patient.request.patient.CreatePatientDTO;
import br.org.apae.api.common.dto.patient.request.patient.UpdatePatientDTO;
import br.org.apae.api.common.dto.patient.response.guardian.GuardianResponseDTO;
import br.org.apae.api.common.dto.patient.response.parent.ParentResponseDTO;
import br.org.apae.api.patient.domain.exceptions.InvalidDataException;
import br.org.apae.api.common.dto.patient.response.patient.PatientResponseDTO;
import br.org.apae.api.common.dto.patient.response.patient.PatientSummaryResponseDTO;
import br.org.apae.api.patient.domain.model.Patient;
import br.org.apae.api.patient.domain.model.Vaccine;
import br.org.apae.api.patient.domain.model.patient.BirthRecord;
import br.org.apae.api.patient.domain.model.patient.Identification;
import br.org.apae.api.patient.domain.model.patient.PersonalInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PatientMapperTest {

    @Mock
    private AddressMapper addressMapper;

    @InjectMocks
    private PatientMapper patientMapper;

    private Address dummyAddress;
    private Set<Vaccine> dummyVaccines;
    private UUID patientId;

    @BeforeEach
    void setUp() {
        patientId = UUID.randomUUID();
        dummyAddress = new Address("Cidade", "12345-678", "SP", "Bairro", "Rua A", "123", "Comple");
        dummyVaccines = Set.of(new Vaccine(UUID.randomUUID(), "BCG"));
    }

    @Test
    void toEntity_ShouldMapAllFields_WhenGivenValidDTO() {
        CreateAddressDTO addressDto = new CreateAddressDTO("Cidade", "12345-678", "SP", "Bairro", "Rua A", "123", "Comple");
        CreatePatientDTO dto = new CreatePatientDTO(
                "Paciente Teste", "Brasileira", LocalDate.of(2010, 1, 1), "999999999",
                "123456", "Cartório X", "12", "34", "11.111.111-1", LocalDate.of(2010, 1, 5), "SSP",
                "111.111.111-11", "12345", "67890", LocalDate.of(2020, 1, 1), true,
                true,
                addressDto, null, null, null
        );

        when(addressMapper.toEntity(addressDto)).thenReturn(dummyAddress);

        Patient entity = patientMapper.toEntity(dto);

        assertNotNull(entity);
        assertEquals(dummyAddress, entity.getAddress());
        assertTrue(entity.getVaccines().isEmpty());
        assertNull(entity.getAllergies());
        assertEquals(dto.fullName(), entity.getFullName());
        assertEquals(dto.nationality(), entity.getBirthplace());
        assertEquals(dto.birthDate(), entity.getBirthDate());
        assertEquals(dto.contact(), entity.getContact());
        assertEquals(dto.isStudent(), entity.isStudent());
        assertEquals(dto.birthCertificateNumber(), entity.getBirthCertificateNumber());
        assertEquals(dto.registryOffice(), entity.getRegistryOffice());
        assertEquals(dto.fls(), entity.getFls());
        assertEquals(dto.book(), entity.getBook());
        assertEquals(dto.registrationDate(), entity.getRegistrationDate());
        assertEquals(dto.rg(), entity.getRg());
        assertEquals(dto.cpf(), entity.getCpf());
        assertEquals(dto.cns(), entity.getCns());
        assertEquals(dto.nis(), entity.getNis());
        assertEquals(dto.issueDate(), entity.getIssueDate());
        assertEquals(dto.issuingAgency(), entity.getIssuingAgency());
    }

    @Test
    void toEntity_ShouldThrow_WhenMandatoryFieldsAreNull() {
        CreatePatientDTO dto = new CreatePatientDTO(
                null, null, null, null,
                null, null, null, null, null, null, null,
                null, null, null, null, false,
                true,
                null, null, null, null
        );

        when(addressMapper.toEntity(null)).thenReturn(null);

        assertThrows(InvalidDataException.class, () -> patientMapper.toEntity(dto));
    }

    @Test
    void updateEntityFromDto_ShouldMapAllFieldsAndPreserveLegacyAllergiesAndVaccines() {
        Patient existingPatient = new Patient(
                patientId,
                new PersonalInfo("Old Name", "BR", LocalDate.now(), "000", "Lactose", false),
                new BirthRecord("000", "0", "0", "0", LocalDate.of(2000, 1, 1)),
                new Identification("0", "0", "0", "0", LocalDate.now(), "SSP"),
                dummyAddress, dummyVaccines
        );

        CreateAddressDTO addressDto = new CreateAddressDTO("Cidade 2", "87654-321", "RJ", "Bairro 2", "Rua B", "321", "C");
        UpdateGuardianDTO guardianDto = new UpdateGuardianDTO("G", "1", "Mãe", null);

        UpdatePatientDTO dto = new UpdatePatientDTO(
                "New Name", "BR", LocalDate.now(), "111", "111", "1", "1", "1",
                "1", LocalDate.now(), "SSP", "1", "1", "1", true,
                true,
                addressDto, guardianDto, List.of()
        );

        when(addressMapper.toEntity(addressDto)).thenReturn(dummyAddress);

        Patient updated = patientMapper.updateEntityFromDto(existingPatient, dto);

        assertNotNull(updated);
        assertEquals(existingPatient.getId(), updated.getId());
        assertEquals(existingPatient.getRegistrationDate(), updated.getRegistrationDate());
        assertEquals(dto.fullName(), updated.getFullName());
        assertEquals(dto.birthCertificateNumber(), updated.getBirthCertificateNumber());
        assertEquals("Lactose", updated.getAllergies());
        assertEquals(dummyVaccines, updated.getVaccines());
    }

    @Test
    void toEntity_ShouldAcceptNullOrEmptyNis() {
        CreateAddressDTO addressDto = new CreateAddressDTO("Cidade", "12345-678", "SP", "Bairro", "Rua A", "123", "Comple");
        CreatePatientDTO dto = new CreatePatientDTO(
                "Paciente Sem NIS", "Brasileira", LocalDate.of(2010, 1, 1), "999999999",
                "123456", "Cartório X", "12", "34", "11.111.111-1", LocalDate.of(2010, 1, 5), "SSP",
                "111.111.111-11", "12345", "", LocalDate.of(2020, 1, 1), true,
                true,
                addressDto, null, null, null
        );

        when(addressMapper.toEntity(addressDto)).thenReturn(dummyAddress);

        Patient entity = patientMapper.toEntity(dto);

        assertNotNull(entity);
        assertNull(entity.getNis());
    }

    @Test
    void updateEntityFromDto_ShouldAcceptEmptyNis() {
        Patient existingPatient = new Patient(
                patientId,
                new PersonalInfo("Old Name", "BR", LocalDate.now(), "000", "None", false),
                new BirthRecord("000", "0", "0", "0", LocalDate.of(2000, 1, 1)),
                new Identification("0", "0", "0", "12345678901", LocalDate.now(), "SSP"),
                dummyAddress, Set.of()
        );

        CreateAddressDTO addressDto = new CreateAddressDTO("Cidade 2", "87654-321", "RJ", "Bairro 2", "Rua B", "321", "C");
        UpdateGuardianDTO guardianDto = new UpdateGuardianDTO("G", "1", "Mãe", null);

        UpdatePatientDTO dto = new UpdatePatientDTO(
                "New Name", "BR", LocalDate.now(), "111", "111", "1", "1", "1",
                "1", LocalDate.now(), "SSP", "1", "1", "", true,
                true,
                addressDto, guardianDto, List.of()
        );

        when(addressMapper.toEntity(addressDto)).thenReturn(dummyAddress);

        Patient updated = patientMapper.updateEntityFromDto(existingPatient, dto);

        assertNotNull(updated);
        assertNull(updated.getNis());
    }

    @Test
    void toEntity_ShouldAcceptNullBirthRegistryFields_WhenBirthCertificateHas32Digits() {
        CreateAddressDTO addressDto = new CreateAddressDTO("Cidade", "12345-678", "SP", "Bairro", "Rua A", "123", "Comple");
        CreatePatientDTO dto = new CreatePatientDTO(
                "Paciente 32 Dígitos", "Brasileira", LocalDate.of(2010, 1, 1), "999999999",
                "12345678901234567890123456789012", null, null, null, "11.111.111-1", LocalDate.of(2010, 1, 5), "SSP",
                "111.111.111-11", "12345", "67890", LocalDate.of(2020, 1, 1), true,
                true,
                addressDto, null, null, null
        );

        when(addressMapper.toEntity(addressDto)).thenReturn(dummyAddress);

        Patient entity = patientMapper.toEntity(dto);

        assertNotNull(entity);
        assertNull(entity.getRegistryOffice());
        assertNull(entity.getFls());
        assertNull(entity.getBook());
    }

    @Test
    void toEntity_ShouldThrow_WhenBirthCertificateHasFewerThan32DigitsAndBirthRegistryFieldsAreNull() {
        CreateAddressDTO addressDto = new CreateAddressDTO("Cidade", "12345-678", "SP", "Bairro", "Rua A", "123", "Comple");
        CreatePatientDTO dto = new CreatePatientDTO(
                "Paciente Certidão Curta", "Brasileira", LocalDate.of(2010, 1, 1), "999999999",
                "123456", null, null, null, "11.111.111-1", LocalDate.of(2010, 1, 5), "SSP",
                "111.111.111-11", "12345", "67890", LocalDate.of(2020, 1, 1), true,
                true,
                addressDto, null, null, null
        );

        when(addressMapper.toEntity(addressDto)).thenReturn(dummyAddress);

        assertThrows(InvalidDataException.class, () -> patientMapper.toEntity(dto));
    }

    @Test
    void updateEntityFromDto_ShouldAcceptNullBirthRegistryFields_WhenBirthCertificateHas32Digits() {
        Patient existingPatient = new Patient(
                patientId,
                new PersonalInfo("Old Name", "BR", LocalDate.now(), "000", "None", false),
                new BirthRecord("000", "0", "0", "0", LocalDate.of(2000, 1, 1)),
                new Identification("0", "0", "0", "12345678901", LocalDate.now(), "SSP"),
                dummyAddress, Set.of()
        );

        CreateAddressDTO addressDto = new CreateAddressDTO("Cidade 2", "87654-321", "RJ", "Bairro 2", "Rua B", "321", "C");
        UpdateGuardianDTO guardianDto = new UpdateGuardianDTO("G", "1", "Mãe", null);

        UpdatePatientDTO dto = new UpdatePatientDTO(
                "New Name", "BR", LocalDate.now(), "111", "123456 78 90 1234 5 67890 123 4567890 12", null, null, null,
                "1", LocalDate.now(), "SSP", "1", "1", "12345678901", true,
                true,
                addressDto, guardianDto, List.of()
        );

        when(addressMapper.toEntity(addressDto)).thenReturn(dummyAddress);

        Patient updated = patientMapper.updateEntityFromDto(existingPatient, dto);

        assertNotNull(updated);
        assertNull(updated.getRegistryOffice());
        assertNull(updated.getFls());
        assertNull(updated.getBook());
    }

    @Test
    void toSummaryResponseDTO_ShouldMapCorrectly() {
        Patient patient = new Patient(
                patientId,
                new PersonalInfo("Paciente", "BR", LocalDate.now(), "123", "None", true),
                new BirthRecord("1", "1", "1", "1", LocalDate.now()),
                new Identification("1", "1", "1", "1", LocalDate.now(), "SSP"),
                dummyAddress, dummyVaccines
        );
        String photoUrl = "http://foto.com";

        PatientSummaryResponseDTO dto = patientMapper.toSummaryResponseDTO(patient, photoUrl);

        assertNotNull(dto);
        assertEquals(patient.getId(), dto.id());
        assertEquals(patient.getFullName(), dto.fullName());
        assertEquals(photoUrl, dto.photoUrl());
        assertNotNull(dto.address());
    }

    @Test
    void toResponseDTO_ShouldMapCorrectly() {
        Patient patient = new Patient(
                patientId,
                new PersonalInfo("Paciente", "BR", LocalDate.now(), "123", "None", true),
                new BirthRecord("1", "1", "1", "1", LocalDate.now()),
                new Identification("1", "1", "1", "1", LocalDate.now(), "SSP"),
                dummyAddress, dummyVaccines
        );

        String photoUrl = "http://foto.com";
        GuardianResponseDTO guardianDto = mock(GuardianResponseDTO.class);
        List<ParentResponseDTO> parentsDto = List.of();

        PatientResponseDTO dto = patientMapper.toResponseDTO(patient, guardianDto, parentsDto, photoUrl);

        assertNotNull(dto);
        assertEquals(patient.getId(), dto.id());
        assertEquals(patient.getFullName(), dto.fullName());
        assertEquals(photoUrl, dto.photoUrl());
        assertNotNull(dto.address());
        assertEquals(guardianDto, dto.guardian());
        assertEquals(parentsDto, dto.parents());
    }

    private static CreatePatientDTO createDtoWithRoles(CreateAddressDTO addressDto, boolean isStudent, Boolean isPatient) {
        return new CreatePatientDTO(
                "Pessoa Teste", "Esperança", LocalDate.of(2010, 1, 1), "999999999",
                "123456", "Cartório X", "12", "34", "1234567", LocalDate.of(2010, 1, 5), "SSP/PB",
                "111.111.111-11", "12345", "67890", LocalDate.of(2020, 1, 1), isStudent,
                isPatient,
                addressDto, null, null, null
        );
    }

    @Test
    void toEntity_ShouldMapStudentOnly() {
        CreateAddressDTO addressDto = new CreateAddressDTO("Cidade", "12345-678", "PB", "Bairro", "Rua A", "123", "C");
        when(addressMapper.toEntity(addressDto)).thenReturn(dummyAddress);

        Patient entity = patientMapper.toEntity(createDtoWithRoles(addressDto, true, false));

        assertTrue(entity.isStudent());
        assertFalse(entity.isPatient());
    }

    @Test
    void toEntity_ShouldDefaultToPatient_WhenIsPatientIsMissing() {
        CreateAddressDTO addressDto = new CreateAddressDTO("Cidade", "12345-678", "PB", "Bairro", "Rua A", "123", "C");
        when(addressMapper.toEntity(addressDto)).thenReturn(dummyAddress);

        Patient entity = patientMapper.toEntity(createDtoWithRoles(addressDto, false, null));

        assertTrue(entity.isPatient());
        assertFalse(entity.isStudent());
    }

    @Test
    void toEntity_ShouldThrow_WhenNeitherPatientNorStudent() {
        CreateAddressDTO addressDto = new CreateAddressDTO("Cidade", "12345-678", "PB", "Bairro", "Rua A", "123", "C");
        when(addressMapper.toEntity(addressDto)).thenReturn(dummyAddress);

        CreatePatientDTO dto = createDtoWithRoles(addressDto, false, false);

        assertThrows(InvalidDataException.class, () -> patientMapper.toEntity(dto));
    }

    @Test
    void updateEntityFromDto_ShouldKeepCurrentIsPatient_WhenFieldIsMissing() {
        Patient studentOnly = new Patient(
                patientId,
                new PersonalInfo("Aluno", "BR", LocalDate.of(2010, 1, 1), null, null, true, false),
                new BirthRecord("000", "0", "0", "0", LocalDate.of(2020, 1, 1)),
                new Identification("0", "0", "0", "0", LocalDate.now(), "SSP"),
                dummyAddress, Set.of()
        );
        CreateAddressDTO addressDto = new CreateAddressDTO("Cidade", "12345-678", "PB", "Bairro", "Rua A", "123", "C");
        UpdatePatientDTO dto = new UpdatePatientDTO(
                "Aluno", "BR", LocalDate.of(2010, 1, 1), "111", "111", "1", "1", "1",
                "1", LocalDate.now(), "SSP", "1", "1", "1", true,
                null,
                addressDto, null, List.of()
        );
        when(addressMapper.toEntity(addressDto)).thenReturn(dummyAddress);

        Patient updated = patientMapper.updateEntityFromDto(studentOnly, dto);

        assertFalse(updated.isPatient());
        assertTrue(updated.isStudent());
    }

    @Test
    void updateEntityFromDto_ShouldApplyCurrentIsPatientBeforeValidatingRoles() {
        Patient currentPatient = new Patient(
                patientId,
                new PersonalInfo("Paciente", "BR", LocalDate.of(2010, 1, 1), null, null, true, true),
                new BirthRecord("000", "0", "0", "0", LocalDate.of(2020, 1, 1)),
                new Identification("0", "0", "0", "0", LocalDate.now(), "SSP"),
                dummyAddress, Set.of()
        );
        CreateAddressDTO addressDto = new CreateAddressDTO("Cidade", "12345-678", "PB", "Bairro", "Rua A", "123", "C");
        UpdatePatientDTO dto = new UpdatePatientDTO(
                "Paciente", "BR", LocalDate.of(2010, 1, 1), null, "000", "0", "0", "0",
                "0", LocalDate.now(), "SSP", "0", "0", null, false, null,
                addressDto, null, List.of()
        );
        when(addressMapper.toEntity(addressDto)).thenReturn(dummyAddress);

        Patient updated = patientMapper.updateEntityFromDto(currentPatient, dto);

        assertFalse(updated.isStudent());
        assertTrue(updated.isPatient());
    }

    @Test
    void updateEntityFromDto_ShouldRejectWhenMissingPatientKeepsBothRolesFalse() {
        Patient currentStudent = new Patient(
                patientId,
                new PersonalInfo("Aluno", "BR", LocalDate.of(2010, 1, 1), null, null, true, false),
                new BirthRecord("000", "0", "0", "0", LocalDate.of(2020, 1, 1)),
                new Identification("0", "0", "0", "0", LocalDate.now(), "SSP"),
                dummyAddress, Set.of()
        );
        CreateAddressDTO addressDto = new CreateAddressDTO("Cidade", "12345-678", "PB", "Bairro", "Rua A", "123", "C");
        UpdatePatientDTO dto = new UpdatePatientDTO(
                "Aluno", "BR", LocalDate.of(2010, 1, 1), null, "000", "0", "0", "0",
                "0", LocalDate.now(), "SSP", "0", "0", null, false, null,
                addressDto, null, List.of()
        );
        when(addressMapper.toEntity(addressDto)).thenReturn(dummyAddress);

        assertThrows(InvalidDataException.class, () -> patientMapper.updateEntityFromDto(currentStudent, dto));
    }
}
