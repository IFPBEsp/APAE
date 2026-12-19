package br.org.apae.api.patient.application.internal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import br.org.apae.api.common.dto.patient.request.disorder.CreateDisorderDTO;
import br.org.apae.api.common.dto.patient.request.disorder.UpdateDisorderDTO;
import br.org.apae.api.common.dto.patient.response.disorder.DisorderResponseDTO;
import br.org.apae.api.patient.application.mappers.DisorderMapper;
import br.org.apae.api.patient.domain.exceptions.DisorderConflictException;
import br.org.apae.api.patient.domain.exceptions.DisorderInUseException;
import br.org.apae.api.patient.domain.exceptions.DisorderNotFoundException;
import br.org.apae.api.patient.domain.model.Disorder;
import br.org.apae.api.patient.domain.repository.AnnualRegistryRepository;
import br.org.apae.api.patient.domain.repository.DisorderRepository;

@ExtendWith(MockitoExtension.class)
class DisorderApplicationServiceImplTest {
    private static final UUID ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    @Mock DisorderRepository repository;
    @Mock AnnualRegistryRepository annualRegistryRepository;
    @Mock DisorderMapper mapper;
    @InjectMocks DisorderApplicationServiceImpl service;

    @Test void createDisorderSavesAndReturnsResponse() {
        CreateDisorderDTO dto = new CreateDisorderDTO("Autismo");
        Disorder entity = new Disorder("Autismo");
        Disorder saved = new Disorder(ID, "Autismo");
        when(repository.findByNameIgnoreCase("Autismo")).thenReturn(Optional.empty());
        when(mapper.toEntity(dto)).thenReturn(entity);
        when(repository.save(entity)).thenReturn(saved);
        DisorderResponseDTO result = service.createDisorder(dto);
        assertEquals(new DisorderResponseDTO(saved, false), result);
        verify(repository).save(entity);
    }

    @Test void createDisorderRejectsDuplicateName() {
        CreateDisorderDTO dto = new CreateDisorderDTO("Autismo");
        when(repository.findByNameIgnoreCase("Autismo")).thenReturn(Optional.of(new Disorder(ID, "Autismo")));
        assertThrows(DisorderConflictException.class, () -> service.createDisorder(dto));
        verifyNoInteractions(mapper);
        verify(repository, never()).save(any());
    }

    @Test void findDisordersReturnsOnlyNamesFound() {
        Disorder found = new Disorder(ID, "Autismo");
        when(repository.findByNameIn(Set.of("Autismo", "TDAH"))).thenReturn(Set.of(found));
        Set<DisorderResponseDTO> result = service.findDisorders(Set.of(new CreateDisorderDTO("Autismo"), new CreateDisorderDTO("TDAH")));
        assertEquals(Set.of(new DisorderResponseDTO(found, false)), result);
        verify(repository).findByNameIn(Set.of("Autismo", "TDAH"));
    }

    @Test void findDisordersFromUpdateDtosDelegatesToFindDisorders() {
        Disorder found = new Disorder(ID, "Autismo");
        DisorderApplicationServiceImpl self = new DisorderApplicationServiceImpl(repository, annualRegistryRepository, mapper);
        ReflectionTestUtils.setField(self, "self", self);
        when(repository.findByNameIn(Set.of("Autismo", "TDAH"))).thenReturn(Set.of(found));
        Set<DisorderResponseDTO> result = self.findDisordersFromUpdateDTOs(Set.of(new UpdateDisorderDTO("Autismo"), new UpdateDisorderDTO("TDAH")));
        assertEquals(Set.of(new DisorderResponseDTO(found, false)), result);
    }

    @Test void findAllDisordersMarksItemsInUse() {
        Disorder inUse = new Disorder(ID, "Autismo");
        Disorder unused = new Disorder(UUID.randomUUID(), "TDAH");
        when(repository.findAll()).thenReturn(List.of(inUse, unused));
        when(annualRegistryRepository.findAllUseDisordersIds()).thenReturn(Set.of(ID));
        assertEquals(List.of(new DisorderResponseDTO(inUse, true), new DisorderResponseDTO(unused, false)), service.findAllDisorders());
    }

    @Test void findDisorderByIdReturnsUseFlag() {
        Disorder entity = new Disorder(ID, "Autismo");
        when(repository.findById(ID)).thenReturn(Optional.of(entity));
        when(annualRegistryRepository.isDisorderInUse(ID)).thenReturn(true);
        assertEquals(new DisorderResponseDTO(entity, true), service.findDisorderById(ID));
    }

    @Test void findDisorderByIdRejectsMissingItem() {
        when(repository.findById(ID)).thenReturn(Optional.empty());
        assertThrows(DisorderNotFoundException.class, () -> service.findDisorderById(ID));
        verifyNoInteractions(annualRegistryRepository);
    }

    @Test void updateDisorderChangesNameAndReturnsUseFlag() {
        Disorder entity = new Disorder(ID, "Autismo");
        when(repository.findById(ID)).thenReturn(Optional.of(entity));
        when(repository.existsByNameIgnoreCaseAndIdNot("TEA", ID)).thenReturn(false);
        when(annualRegistryRepository.isDisorderInUse(ID)).thenReturn(true);
        assertEquals(new DisorderResponseDTO(ID, "TEA", true), service.updateDisorder(ID, new UpdateDisorderDTO("TEA")));
    }

    @Test void updateDisorderRejectsDuplicateName() {
        when(repository.findById(ID)).thenReturn(Optional.of(new Disorder(ID, "Autismo")));
        when(repository.existsByNameIgnoreCaseAndIdNot("TEA", ID)).thenReturn(true);
        assertThrows(DisorderConflictException.class, () -> service.updateDisorder(ID, new UpdateDisorderDTO("TEA")));
        verifyNoInteractions(annualRegistryRepository);
    }

    @Test void updateDisorderRejectsMissingItem() {
        when(repository.findById(ID)).thenReturn(Optional.empty());
        assertThrows(DisorderNotFoundException.class, () -> service.updateDisorder(ID, new UpdateDisorderDTO("TEA")));
    }

    @Test void deleteDisorderDeletesUnusedItem() {
        when(repository.existsById(ID)).thenReturn(true);
        when(annualRegistryRepository.isDisorderInUse(ID)).thenReturn(false);
        service.deleteDisorder(ID);
        verify(repository).deleteById(ID);
        verify(repository).flush();
    }

    @Test void deleteDisorderRejectsMissingItem() {
        when(repository.existsById(ID)).thenReturn(false);
        assertThrows(DisorderNotFoundException.class, () -> service.deleteDisorder(ID));
        verifyNoInteractions(annualRegistryRepository);
    }

    @Test void deleteDisorderRejectsItemInUse() {
        when(repository.existsById(ID)).thenReturn(true);
        when(annualRegistryRepository.isDisorderInUse(ID)).thenReturn(true);
        assertThrows(DisorderInUseException.class, () -> service.deleteDisorder(ID));
        verify(repository, never()).deleteById(ID);
    }

    @Test void deleteDisorderTranslatesIntegrityViolationToInUse() {
        when(repository.existsById(ID)).thenReturn(true);
        when(annualRegistryRepository.isDisorderInUse(ID)).thenReturn(false);
        doThrow(new DataIntegrityViolationException("constraint")).when(repository).flush();
        assertThrows(DisorderInUseException.class, () -> service.deleteDisorder(ID));
    }
}
