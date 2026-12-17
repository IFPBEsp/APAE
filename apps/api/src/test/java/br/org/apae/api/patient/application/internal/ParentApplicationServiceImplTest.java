package br.org.apae.api.patient.application.internal;

import br.org.apae.api.common.dto.patient.request.parent.CreateParentDTO;
import br.org.apae.api.common.dto.patient.request.parent.UpdateParentDTO;
import br.org.apae.api.common.dto.patient.response.parent.ParentResponseDTO;
import br.org.apae.api.patient.application.mappers.ParentMapper;
import br.org.apae.api.patient.domain.model.Parent;
import br.org.apae.api.patient.domain.repository.ParentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ParentApplicationServiceImplTest {
    @Mock ParentRepository parentRepository;
    @Mock ParentMapper parentMapper;
    @Mock PatientDomainService patientDomainService;
    @InjectMocks ParentApplicationServiceImpl service;

    @Test
    void createsAndFindsParents() {
        UUID patientId = UUID.randomUUID();
        List<CreateParentDTO> inputs = List.of(new CreateParentDTO("Carlos", null, null, "Professor", true, "Pai"));
        List<Parent> entities = List.of(new Parent("Carlos", null, null, true, "Professor", "Pai", patientId));
        List<Parent> saved = List.of(new Parent(UUID.randomUUID(), "Carlos", null, null, true, "Professor", "Pai", patientId));
        List<ParentResponseDTO> expected = List.of(new ParentResponseDTO(saved.getFirst()));
        when(parentMapper.toEntityList(inputs, patientId)).thenReturn(entities);
        when(parentRepository.saveAll(entities)).thenReturn(saved);
        when(parentMapper.toResponseDTOList(saved)).thenReturn(expected);
        assertEquals(expected, service.createParents(inputs, patientId));
        verify(patientDomainService).getByIdOrThrow(patientId);

        when(parentRepository.findAllByPatientId(patientId)).thenReturn(saved);
        assertEquals(expected, service.findParentsByPatientId(patientId));
    }

    @Test
    void updateDeletesPreviousParentsAndReplacesThem() {
        UUID patientId = UUID.randomUUID();
        List<Parent> previous = List.of(new Parent("Old", null, null, true, null, "Pai", patientId));
        List<UpdateParentDTO> inputs = List.of(new UpdateParentDTO("New", null, null, "Teacher", true, "Mãe"));
        List<Parent> replacement = List.of(new Parent("New", null, null, true, "Teacher", "Mãe", patientId));
        List<ParentResponseDTO> expected = List.of(new ParentResponseDTO(replacement.getFirst()));
        when(parentRepository.findAllByPatientId(patientId)).thenReturn(previous);
        when(parentMapper.updateEntityListFromDto(inputs, patientId)).thenReturn(replacement);
        when(parentMapper.toResponseDTOList(replacement)).thenReturn(expected);

        assertEquals(expected, service.updateParents(inputs, patientId));
        verify(parentRepository).deleteAll(previous);
        verify(parentRepository).saveAll(replacement);
    }

    @Test
    void updateWithEmptyListDeletesExistingParentsAndSavesEmptyList() {
        UUID patientId = UUID.randomUUID();
        List<Parent> previous = List.of(new Parent("Old", null, null, true, null, "Pai", patientId));
        when(parentRepository.findAllByPatientId(patientId)).thenReturn(previous);
        when(parentMapper.updateEntityListFromDto(List.of(), patientId)).thenReturn(List.of());
        when(parentMapper.toResponseDTOList(List.of())).thenReturn(List.of());

        assertEquals(List.of(), service.updateParents(List.of(), patientId));
        verify(parentRepository).deleteAll(previous);
        verify(parentRepository).saveAll(List.of());
    }
}
