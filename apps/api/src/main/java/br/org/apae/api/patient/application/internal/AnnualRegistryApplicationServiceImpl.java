package br.org.apae.api.patient.application.internal;

import java.time.Year;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import br.org.apae.api.common.dto.servicearea.response.ServiceAreaResponseDTO;
import br.org.apae.api.patient.domain.exceptions.RegistryNotFoundException;
import br.org.apae.api.patient.domain.exceptions.RegistryOwnershipException;
import br.org.apae.api.professional.domain.exceptions.ServiceAreaNotFoundException;
import br.org.apae.api.servicearea.application.interfaces.ServiceAreaApplicationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import br.org.apae.api.common.dto.patient.request.annualregistry.CreateAnnualRegistryDTO;
import br.org.apae.api.common.dto.patient.request.annualregistry.UpdateAnnualRegistryDTO;
import br.org.apae.api.common.dto.patient.request.annualregistry.ReplaceAnnualRegistryDTO;
import br.org.apae.api.common.dto.patient.response.annualregistry.AnnualRegistryResponseDTO;
import br.org.apae.api.common.dto.patient.response.disorder.DisorderResponseDTO;
import br.org.apae.api.common.dto.patient.response.vaccine.VaccineResponseDTO;
import br.org.apae.api.patient.application.interfaces.AnnualRegistryApplicationService;
import br.org.apae.api.patient.application.interfaces.DisorderApplicationService;
import br.org.apae.api.patient.application.interfaces.VaccineApplicationService;
import br.org.apae.api.patient.application.mappers.AnnualRegistryMapper;
import br.org.apae.api.patient.domain.exceptions.AnnualRegistryConflictException;
import br.org.apae.api.patient.domain.exceptions.DisorderMismatchException;
import br.org.apae.api.patient.domain.model.AnnualRegistry;
import br.org.apae.api.patient.domain.repository.AnnualRegistryRepository;

@Service
public class AnnualRegistryApplicationServiceImpl implements AnnualRegistryApplicationService {

    private final AnnualRegistryRepository annualRegistryRepository;
    private final AnnualRegistryMapper annualRegistryMapper;
    private final DisorderApplicationService disorderService;
    private final PatientDomainService patientDomainService;
    private final ServiceAreaApplicationService serviceAreaService;
    private final VaccineApplicationService vaccineService;

    public AnnualRegistryApplicationServiceImpl(AnnualRegistryRepository annualRegistryRepository,
                                                AnnualRegistryMapper annualRegistryMapper, DisorderApplicationService disorderService,
                                                PatientDomainService patientDomainService, ServiceAreaApplicationService serviceAreaService,
                                                VaccineApplicationService vaccineService) {
        this.annualRegistryRepository = annualRegistryRepository;
        this.annualRegistryMapper = annualRegistryMapper;
        this.disorderService = disorderService;
        this.patientDomainService = patientDomainService;
        this.serviceAreaService = serviceAreaService;
        this.vaccineService = vaccineService;
    }

    @Override
    @Transactional
    public AnnualRegistryResponseDTO createRegistry(CreateAnnualRegistryDTO createAnnualRegistryDTO, UUID patientId) {
        patientDomainService.getByIdOrThrow(patientId);

        annualRegistryRepository
                .findByPatientIdAndYear(patientId, createAnnualRegistryDTO.year().getValue())
                .ifPresent(registry -> {
                    throw new AnnualRegistryConflictException(createAnnualRegistryDTO.year());
                });

        Set<DisorderResponseDTO> disorderDtos = disorderService
                .findDisorders(createAnnualRegistryDTO.disorders());

        if (createAnnualRegistryDTO.disorders().size() != disorderDtos.size()) {
            throw new DisorderMismatchException();
        }

        Set<ServiceAreaResponseDTO> serviceAreaResponseDTOS = serviceAreaService.
                findServiceAreas(createAnnualRegistryDTO.serviceArea());

        if (createAnnualRegistryDTO.serviceArea().size() != serviceAreaResponseDTOS.size()) {
            throw new ServiceAreaNotFoundException();
        }

        Set<VaccineResponseDTO> vaccineDtos = vaccineService.findVaccines(createAnnualRegistryDTO.vaccines());

        AnnualRegistry registry = annualRegistryMapper.toEntity(createAnnualRegistryDTO, disorderDtos, serviceAreaResponseDTOS, vaccineDtos, patientId);
        AnnualRegistry registrySaved = annualRegistryRepository.save(registry);

        return annualRegistryMapper.toResponseDTO(registrySaved);
    }

    @Override
    @Transactional(readOnly = true)
    public AnnualRegistryResponseDTO findRegistryByPatientAndYear(UUID patientId, Year year) {
        patientDomainService.getByIdOrThrow(patientId);

        AnnualRegistry registry = annualRegistryRepository
                .findByPatientIdAndYear(patientId, year.getValue())
                .orElseThrow(() -> new RegistryNotFoundException(year));

        return annualRegistryMapper.toResponseDTO(registry);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> listYearsByPatient(UUID patientId) {
        patientDomainService.getByIdOrThrow(patientId);
        return annualRegistryRepository.findYearsByPatientId(patientId);
    }

    @Override
    @Transactional
    public AnnualRegistryResponseDTO updateRegistry(UUID patientId, UUID registryId, UpdateAnnualRegistryDTO updateDto) {
        patientDomainService.getByIdOrThrow(patientId);

        AnnualRegistry registry = annualRegistryRepository.findById(registryId)
                .orElseThrow(() -> new RegistryNotFoundException(registryId));

        if (!registry.getPatientId().equals(patientId)) {
            throw new RegistryOwnershipException(patientId, registryId);
        }

        Optional<AnnualRegistry> conflictCheck = annualRegistryRepository
                .findByPatientIdAndYear(patientId, updateDto.year().getValue());

        if (conflictCheck.isPresent() && !conflictCheck.get().getId().equals(registryId)) {
            throw new AnnualRegistryConflictException(updateDto.year());
        }

        AnnualRegistry updatedRegistry = annualRegistryMapper.updateEntityFromDto(registry, updateDto);

        AnnualRegistry registrySaved = annualRegistryRepository.save(updatedRegistry);
        return annualRegistryMapper.toResponseDTO(registrySaved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> findAllRegistryYears() {
        return annualRegistryRepository.findDistinctYears();
    }

    @Override
    @Transactional
    public AnnualRegistryResponseDTO replaceRegistry(UUID patientId, UUID registryId, ReplaceAnnualRegistryDTO replaceDto) {
        patientDomainService.getByIdOrThrow(patientId);

        AnnualRegistry registry = annualRegistryRepository.findById(registryId)
                .orElseThrow(() -> new RegistryNotFoundException(registryId));

        if (!registry.getPatientId().equals(patientId)) {
            throw new RegistryOwnershipException(patientId, registryId);
        }

        Set<DisorderResponseDTO> disorderDtos = disorderService
                .findDisorders(replaceDto.disorders());

        if (replaceDto.disorders().size() != disorderDtos.size()) {
            throw new DisorderMismatchException();
        }

        Set<ServiceAreaResponseDTO> serviceAreaResponseDTOS = serviceAreaService
                .findServiceAreas(replaceDto.serviceAreas());

        if (replaceDto.serviceAreas().size() != serviceAreaResponseDTOS.size()) {
            throw new ServiceAreaNotFoundException();
        }

        Set<VaccineResponseDTO> vaccineDtos = vaccineService.findVaccines(replaceDto.vaccines());

        AnnualRegistry replacedRegistry = annualRegistryMapper.replaceEntityFromDto(registry, replaceDto, disorderDtos, serviceAreaResponseDTOS, vaccineDtos);

        AnnualRegistry registrySaved = annualRegistryRepository.save(replacedRegistry);
        return annualRegistryMapper.toResponseDTO(registrySaved);
    }


    @Override
    @Transactional
    public void deleteRegistry(UUID patientId, UUID registryId) {
        patientDomainService.getByIdOrThrow(patientId);

        AnnualRegistry registry = annualRegistryRepository.findById(registryId)
                .orElseThrow(() -> new RegistryNotFoundException(registryId));

        if (!registry.getPatientId().equals(patientId)) {
            throw new RegistryOwnershipException(patientId, registryId);
        }

        annualRegistryRepository.delete(registry);
    }
}