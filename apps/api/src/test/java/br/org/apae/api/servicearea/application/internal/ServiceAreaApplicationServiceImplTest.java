package br.org.apae.api.servicearea.application.internal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.org.apae.api.common.dto.servicearea.request.CreateServiceAreaDTO;
import br.org.apae.api.common.dto.servicearea.request.UpdateServiceAreaDTO;
import br.org.apae.api.common.dto.servicearea.response.ServiceAreaResponseDTO;
import br.org.apae.api.professional.domain.exceptions.ServiceAreaConflictException;
import br.org.apae.api.professional.domain.exceptions.ServiceAreaNotFoundException;
import br.org.apae.api.servicearea.application.mappers.ServiceAreaMapper;
import br.org.apae.api.servicearea.domain.model.ServiceArea;
import br.org.apae.api.servicearea.domain.repository.ServiceAreaRepository;

@ExtendWith(MockitoExtension.class)
class ServiceAreaApplicationServiceImplTest {
    @Mock ServiceAreaRepository repository;
    @Mock ServiceAreaMapper mapper;
    @InjectMocks ServiceAreaApplicationServiceImpl service;

    @Test void createServiceAreaSavesAndReturnsResponse() {
        CreateServiceAreaDTO dto = new CreateServiceAreaDTO("Fisioterapia");
        ServiceArea entity = new ServiceArea("Fisioterapia");
        ServiceArea saved = new ServiceArea(1, "Fisioterapia");
        ServiceAreaResponseDTO response = new ServiceAreaResponseDTO(saved);
        when(repository.existsByArea("Fisioterapia")).thenReturn(false);
        when(mapper.toEntity(dto)).thenReturn(entity);
        when(repository.save(entity)).thenReturn(saved);
        when(mapper.toResponseDTO(saved)).thenReturn(response);
        assertSame(response, service.createServiceArea(dto));
    }

    @Test void createServiceAreaRejectsDuplicateName() {
        when(repository.existsByArea("Fisioterapia")).thenReturn(true);
        assertThrows(ServiceAreaConflictException.class, () -> service.createServiceArea(new CreateServiceAreaDTO("Fisioterapia")));
        verifyNoInteractions(mapper);
        verify(repository, never()).save(any());
    }

    @Test void updateServiceAreaChangesAreaAndReturnsResponse() {
        ServiceArea entity = new ServiceArea(1, "Fisioterapia");
        UpdateServiceAreaDTO dto = new UpdateServiceAreaDTO("Terapia ocupacional");
        ServiceAreaResponseDTO response = new ServiceAreaResponseDTO(1, dto.area());
        when(repository.findById(1)).thenReturn(Optional.of(entity));
        when(repository.existsByArea(dto.area())).thenReturn(false);
        when(mapper.updateEntityFromDto(entity, dto)).thenAnswer(invocation -> {
            entity.setArea(dto.area());
            return entity;
        });
        when(mapper.toResponseDTO(entity)).thenReturn(response);
        assertSame(response, service.updateServiceArea(1, dto));
        verify(repository).save(entity);
    }

    @Test void updateServiceAreaRejectsDuplicateName() {
        when(repository.findById(1)).thenReturn(Optional.of(new ServiceArea(1, "Fisioterapia")));
        when(repository.existsByArea("Terapia ocupacional")).thenReturn(true);
        assertThrows(ServiceAreaConflictException.class, () -> service.updateServiceArea(1, new UpdateServiceAreaDTO("Terapia ocupacional")));
        verify(repository, never()).save(any());
        verifyNoInteractions(mapper);
    }

    @Test void updateServiceAreaAllowsCaseOnlyNameDifference() {
        ServiceArea entity = new ServiceArea(1, "Fisioterapia");
        UpdateServiceAreaDTO dto = new UpdateServiceAreaDTO("FISIOTERAPIA");
        when(repository.findById(1)).thenReturn(Optional.of(entity));
        when(mapper.updateEntityFromDto(entity, dto)).thenAnswer(invocation -> {
            entity.setArea(dto.area());
            return entity;
        });
        when(mapper.toResponseDTO(entity)).thenAnswer(invocation -> new ServiceAreaResponseDTO(entity));
        assertEquals("FISIOTERAPIA", service.updateServiceArea(1, dto).area());
        verify(repository, never()).existsByArea(any());
    }

    @Test void updateServiceAreaRejectsMissingItem() {
        when(repository.findById(1)).thenReturn(Optional.empty());
        assertThrows(ServiceAreaNotFoundException.class, () -> service.updateServiceArea(1, new UpdateServiceAreaDTO("Terapia")));
    }

    @Test void findServiceAreaByIdReturnsMappedArea() {
        ServiceArea entity = new ServiceArea(1, "Fisioterapia");
        ServiceAreaResponseDTO response = new ServiceAreaResponseDTO(entity);
        when(repository.findById(1)).thenReturn(Optional.of(entity));
        when(mapper.toResponseDTO(entity)).thenReturn(response);
        assertSame(response, service.findServiceAreaById(1));
    }

    @Test void findServiceAreaByIdRejectsMissingItem() {
        when(repository.findById(1)).thenReturn(Optional.empty());
        assertThrows(ServiceAreaNotFoundException.class, () -> service.findServiceAreaById(1));
    }

    @Test void findServiceAreaByAreaReturnsMappedArea() {
        ServiceArea entity = new ServiceArea(1, "Fisioterapia");
        ServiceAreaResponseDTO response = new ServiceAreaResponseDTO(entity);
        when(repository.findByArea("Fisioterapia")).thenReturn(Optional.of(entity));
        when(mapper.toResponseDTO(entity)).thenReturn(response);
        assertSame(response, service.findServiceAreaByArea("Fisioterapia"));
    }

    @Test void findServiceAreaByAreaRejectsMissingItem() {
        when(repository.findByArea("Fisioterapia")).thenReturn(Optional.empty());
        assertThrows(ServiceAreaNotFoundException.class, () -> service.findServiceAreaByArea("Fisioterapia"));
    }

    @Test void findServiceAreasReturnsOnlyNamesFound() {
        ServiceArea entity = new ServiceArea(1, "Fisioterapia");
        ServiceAreaResponseDTO response = new ServiceAreaResponseDTO(entity);
        when(repository.findByAreaIn(Set.of("Fisioterapia", "Psicologia"))).thenReturn(Set.of(entity));
        when(mapper.toResponseDTO(entity)).thenReturn(response);
        assertEquals(Set.of(response), service.findServiceAreas(Set.of(new CreateServiceAreaDTO("Fisioterapia"), new CreateServiceAreaDTO("Psicologia"))));
    }

    @Test void deleteServiceAreaDeletesExistingArea() {
        when(repository.existsById(1)).thenReturn(true);
        service.deleteServiceArea(1);
        verify(repository).deleteById(1);
    }

    @Test void deleteServiceAreaRejectsMissingItem() {
        when(repository.existsById(1)).thenReturn(false);
        assertThrows(ServiceAreaNotFoundException.class, () -> service.deleteServiceArea(1));
        verify(repository, never()).deleteById(any());
    }

    @Test void findAllServiceAreasReturnsMappedList() {
        ServiceArea first = new ServiceArea(1, "Fisioterapia");
        ServiceArea second = new ServiceArea(2, "Psicologia");
        ServiceAreaResponseDTO firstResponse = new ServiceAreaResponseDTO(first);
        ServiceAreaResponseDTO secondResponse = new ServiceAreaResponseDTO(second);
        when(repository.findAll()).thenReturn(List.of(first, second));
        when(mapper.toResponseDTO(first)).thenReturn(firstResponse);
        when(mapper.toResponseDTO(second)).thenReturn(secondResponse);
        assertEquals(List.of(firstResponse, secondResponse), service.findAllServiceAreas());
    }
}
