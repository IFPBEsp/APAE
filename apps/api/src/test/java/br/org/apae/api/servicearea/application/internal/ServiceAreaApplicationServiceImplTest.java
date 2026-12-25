package br.org.apae.api.servicearea.application.internal;

import br.org.apae.api.patient.domain.repository.AnnualRegistryRepository;
import br.org.apae.api.professional.domain.exceptions.ServiceAreaNotFoundException;
import br.org.apae.api.professional.domain.repository.HealthProfessionalRepository;
import br.org.apae.api.servicearea.application.mappers.ServiceAreaMapper;
import br.org.apae.api.servicearea.domain.exceptions.ServiceAreaInUseException;
import br.org.apae.api.servicearea.domain.repository.ServiceAreaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ServiceAreaApplicationServiceImplTest {

    @Mock private ServiceAreaRepository repository;
    @Mock private ServiceAreaMapper mapper;
    @Mock private HealthProfessionalRepository professionalRepository;
    @Mock private AnnualRegistryRepository annualRegistryRepository;
    @InjectMocks private ServiceAreaApplicationServiceImpl service;

    @Test
    void shouldRejectDeletionWhenAreaIsUsedByProfessional() {
        when(repository.existsById(1)).thenReturn(true);
        when(professionalRepository.existsByServiceArea_Id(1)).thenReturn(true);

        assertThrows(ServiceAreaInUseException.class, () -> service.deleteServiceArea(1));
        verify(repository, never()).deleteById(1);
    }

    @Test
    void shouldRejectDeletionWhenAreaIsUsedByAnnualRegistry() {
        when(repository.existsById(1)).thenReturn(true);
        when(annualRegistryRepository.isServiceAreaInUse(1)).thenReturn(true);

        assertThrows(ServiceAreaInUseException.class, () -> service.deleteServiceArea(1));
        verify(repository, never()).deleteById(1);
    }

    @Test
    void shouldDeleteAreaWithoutReferences() {
        when(repository.existsById(1)).thenReturn(true);

        service.deleteServiceArea(1);

        verify(repository).deleteById(1);
        verify(repository).flush();
    }

    @Test
    void shouldRejectDeletionWhenReferenceIsAddedDuringDeletion() {
        when(repository.existsById(1)).thenReturn(true);
        doThrow(new DataIntegrityViolationException("Foreign key")).when(repository).flush();

        assertThrows(ServiceAreaInUseException.class, () -> service.deleteServiceArea(1));
    }

    @Test
    void shouldRejectDeletionWhenAreaDoesNotExist() {
        assertThrows(ServiceAreaNotFoundException.class, () -> service.deleteServiceArea(1));
        verify(repository, never()).deleteById(1);
        verifyNoInteractions(professionalRepository, annualRegistryRepository);
    }
}
