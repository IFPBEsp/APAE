package br.org.apae.api.patient.application.internal;

import br.org.apae.api.address.domain.model.Address;
import br.org.apae.api.common.dto.address.CreateAddressDTO;
import br.org.apae.api.common.dto.patient.request.guardian.CreateGuardianDTO;
import br.org.apae.api.common.dto.patient.request.guardian.UpdateGuardianDTO;
import br.org.apae.api.common.dto.patient.response.guardian.GuardianResponseDTO;
import br.org.apae.api.patient.application.mappers.GuardianMapper;
import br.org.apae.api.patient.domain.exceptions.GuardianNotFoundException;
import br.org.apae.api.patient.domain.model.Guardian;
import br.org.apae.api.patient.domain.repository.GuardianRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GuardianApplicationServiceImplTest {
    @Mock GuardianRepository guardianRepository;
    @Mock GuardianMapper guardianMapper;
    @Mock PatientDomainService patientDomainService;
    @InjectMocks GuardianApplicationServiceImpl service;

    @Test
    void createsGuardianAfterCheckingPatientAndMapsSavedEntity() {
        UUID patientId = UUID.randomUUID();
        CreateGuardianDTO input = new CreateGuardianDTO("Ana", "999", "Mãe",
                new CreateAddressDTO("Recife", "50000-000", "PE", "Centro", "Rua A", "10", null));
        Guardian entity = new Guardian("Ana", "999", "Mãe", org.mockito.Mockito.mock(Address.class), patientId);
        Guardian saved = new Guardian(UUID.randomUUID(), "Ana", "999", "Mãe", org.mockito.Mockito.mock(Address.class), patientId);
        GuardianResponseDTO expected = org.mockito.Mockito.mock(GuardianResponseDTO.class);
        when(guardianMapper.toEntity(input, patientId)).thenReturn(entity);
        when(guardianRepository.save(entity)).thenReturn(saved);
        when(guardianMapper.toResponseDTO(saved)).thenReturn(expected);

        assertEquals(expected, service.createGuardian(input, patientId));
        verify(patientDomainService).getByIdOrThrow(patientId);
        verify(guardianRepository).save(entity);
    }

    @Test
    void findsGuardianAndThrowsWhenPatientHasNoGuardian() {
        UUID patientId = UUID.randomUUID();
        Guardian guardian = new Guardian("Ana", null, "Mãe", org.mockito.Mockito.mock(Address.class), patientId);
        GuardianResponseDTO expected = org.mockito.Mockito.mock(GuardianResponseDTO.class);
        when(guardianRepository.findByPatientId(patientId)).thenReturn(Optional.of(guardian));
        when(guardianMapper.toResponseDTO(guardian)).thenReturn(expected);
        assertEquals(expected, service.findGuardianByPatientId(patientId));

        when(guardianRepository.findByPatientId(patientId)).thenReturn(Optional.empty());
        assertThrows(GuardianNotFoundException.class, () -> service.findGuardianByPatientId(patientId));
    }

    @Test
    void updatesGuardianFieldsAndSavesUpdatedEntity() {
        UUID patientId = UUID.randomUUID();
        Guardian existing = new Guardian(UUID.randomUUID(), "Ana", "111", "Mãe", org.mockito.Mockito.mock(Address.class), patientId);
        Guardian updated = new Guardian(existing.getId(), "Beatriz", "222", "Avó", org.mockito.Mockito.mock(Address.class), patientId);
        UpdateGuardianDTO input = new UpdateGuardianDTO("Beatriz", "222", "Avó",
                new CreateAddressDTO("Recife", "50000-000", "PE", "Boa Vista", "Rua B", "20", null));
        GuardianResponseDTO expected = org.mockito.Mockito.mock(GuardianResponseDTO.class);
        when(guardianRepository.findByPatientId(patientId)).thenReturn(Optional.of(existing));
        when(guardianMapper.updateEntityFromDto(existing, input, patientId)).thenReturn(updated);
        when(guardianMapper.toResponseDTO(updated)).thenReturn(expected);

        assertEquals(expected, service.updateGuardian(input, patientId));
        verify(guardianRepository).save(updated);
        assertEquals("Beatriz", updated.getName());
        assertEquals("222", updated.getContact());
        assertEquals("Avó", updated.getKinship());
    }
}
