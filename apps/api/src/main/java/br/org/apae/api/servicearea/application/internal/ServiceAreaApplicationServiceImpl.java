package br.org.apae.api.servicearea.application.internal;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import br.org.apae.api.common.dto.servicearea.request.CreateServiceAreaDTO;
import br.org.apae.api.common.dto.servicearea.request.UpdateServiceAreaDTO;
import br.org.apae.api.common.dto.servicearea.response.ServiceAreaResponseDTO;
import br.org.apae.api.professional.domain.exceptions.ServiceAreaConflictException;
import br.org.apae.api.professional.domain.exceptions.ServiceAreaNotFoundException;
import br.org.apae.api.professional.domain.repository.HealthProfessionalRepository;
import br.org.apae.api.patient.domain.repository.AnnualRegistryRepository;
import br.org.apae.api.servicearea.application.interfaces.ServiceAreaApplicationService;
import br.org.apae.api.servicearea.application.mappers.ServiceAreaMapper;
import br.org.apae.api.servicearea.domain.model.ServiceArea;
import br.org.apae.api.servicearea.domain.exceptions.ServiceAreaInUseException;
import br.org.apae.api.servicearea.domain.repository.ServiceAreaRepository;

@Service
public class ServiceAreaApplicationServiceImpl implements ServiceAreaApplicationService {

    private final ServiceAreaRepository repository;
    private final ServiceAreaMapper mapper;
    private final HealthProfessionalRepository healthProfessionalRepository;
    private final AnnualRegistryRepository annualRegistryRepository;

    public ServiceAreaApplicationServiceImpl(ServiceAreaRepository repository, ServiceAreaMapper mapper,
            HealthProfessionalRepository healthProfessionalRepository, AnnualRegistryRepository annualRegistryRepository) {
        this.repository = repository;
        this.mapper = mapper;
        this.healthProfessionalRepository = healthProfessionalRepository;
        this.annualRegistryRepository = annualRegistryRepository;
    }

    @Override
    @Transactional
    public ServiceAreaResponseDTO createServiceArea(CreateServiceAreaDTO dto) {
        if (repository.existsByArea(dto.area())) {
            throw new ServiceAreaConflictException();
        }

        ServiceArea serviceAreaToSave = mapper.toEntity(dto);
        ServiceArea savedServiceArea = repository.save(serviceAreaToSave);

        return mapper.toResponseDTO(savedServiceArea);
    }

    @Override
    @Transactional
    public ServiceAreaResponseDTO updateServiceArea(Integer id, UpdateServiceAreaDTO dto) {
        ServiceArea entityToUpdate = repository.findById(id)
                .orElseThrow(ServiceAreaNotFoundException::new);

        if (!entityToUpdate.getArea().equalsIgnoreCase(dto.area()) && repository.existsByArea(dto.area())) {
            throw new ServiceAreaConflictException();
        }

        ServiceArea updatedServiceArea = mapper.updateEntityFromDto(entityToUpdate, dto);
        repository.save(updatedServiceArea);

        return mapper.toResponseDTO(updatedServiceArea);
    }

    @Override
    @Transactional(readOnly = true)
    public ServiceAreaResponseDTO findServiceAreaById(Integer id) {
        return repository.findById(id)
                .map(mapper::toResponseDTO)
                .orElseThrow(ServiceAreaNotFoundException::new);
    }

    @Override
    @Transactional(readOnly = true)
    public ServiceAreaResponseDTO findServiceAreaByArea(String area) {
        return repository.findByArea(area)
                .map(mapper::toResponseDTO)
                .orElseThrow(ServiceAreaNotFoundException::new);
    }

    @Transactional(readOnly = true)
    @Override
    public Set<ServiceAreaResponseDTO> findServiceAreas(Set<CreateServiceAreaDTO> servicesNames) {
        Set<String> areas = servicesNames.stream()
                .map(CreateServiceAreaDTO::area)
                .collect(Collectors.toSet());

        Set<ServiceArea> serviceAreas = repository.findByAreaIn(areas);

        return serviceAreas.stream()
                .map(mapper::toResponseDTO)
                .collect(Collectors.toSet());
    }

    @Override
    @Transactional
    public void deleteServiceArea(Integer id) {
        if (!repository.existsById(id)) {
            throw new ServiceAreaNotFoundException();
        }
        if (healthProfessionalRepository.existsByServiceArea_Id(id) || annualRegistryRepository.isServiceAreaInUse(id)) {
            throw new ServiceAreaInUseException();
        }
        try {
            repository.deleteById(id);
            repository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ServiceAreaInUseException();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceAreaResponseDTO> findAllServiceAreas() {
        return repository.findAll().stream().map(mapper::toResponseDTO).toList();
    }
}

