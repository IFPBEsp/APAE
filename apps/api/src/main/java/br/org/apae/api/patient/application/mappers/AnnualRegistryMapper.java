package br.org.apae.api.patient.application.mappers;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import br.org.apae.api.common.dto.servicearea.response.ServiceAreaResponseDTO;
import br.org.apae.api.servicearea.application.mappers.ServiceAreaMapper;
import br.org.apae.api.servicearea.domain.model.ServiceArea;
import org.springframework.stereotype.Component;

import br.org.apae.api.common.dto.patient.request.annualregistry.CreateAnnualRegistryDTO;
import br.org.apae.api.common.dto.patient.request.annualregistry.ReplaceAnnualRegistryDTO;
import br.org.apae.api.common.dto.patient.request.annualregistry.UpdateAnnualRegistryDTO;
import br.org.apae.api.common.dto.patient.response.annualregistry.AnnualRegistryResponseDTO;
import br.org.apae.api.common.dto.patient.response.disorder.DisorderResponseDTO;
import br.org.apae.api.common.dto.patient.response.vaccine.VaccineResponseDTO;
import br.org.apae.api.patient.domain.model.AnnualRegistry;
import br.org.apae.api.patient.domain.model.Disorder;
import br.org.apae.api.patient.domain.model.Vaccine;

@Component
public class AnnualRegistryMapper {
    private final DisorderMapper disorderMapper;
    private final ServiceAreaMapper serviceAreaMapper;
    private final VaccineMapper vaccineMapper;

    public AnnualRegistryMapper(DisorderMapper disorderMapper, ServiceAreaMapper serviceAreaMapper, VaccineMapper vaccineMapper) {
        this.disorderMapper = disorderMapper;
        this.serviceAreaMapper = serviceAreaMapper;
        this.vaccineMapper = vaccineMapper;
    }

    public AnnualRegistry toEntity(CreateAnnualRegistryDTO dto, Set<DisorderResponseDTO> disorderDtos, Set<ServiceAreaResponseDTO> serviceAreaResponseDTOS, Set<VaccineResponseDTO> vaccineDtos, UUID patientId) {
        Set<Disorder> disorders = this.disorderMapper.toEntitySetFromResponse(disorderDtos);
        Set<ServiceArea> serviceAreas = this.serviceAreaMapper.toEntitySetFromResponse(serviceAreaResponseDTOS);
        Set<Vaccine> vaccines = this.vaccineMapper.toEntitySetFromResponse(vaccineDtos);

        return new AnnualRegistry(
                dto.bpc(),
                dto.diseases(),
                dto.allergies(),
                dto.continuousMedication(),
                dto.familyIncome(),
                dto.year().getValue(),
                patientId,
                disorders,
                serviceAreas,
                vaccines
        );
    }

    public AnnualRegistry updateEntityFromDto(AnnualRegistry entity, UpdateAnnualRegistryDTO dto) {
        entity.setYear(dto.year().getValue());
        return entity;
    }

    public AnnualRegistry replaceEntityFromDto(AnnualRegistry entity, ReplaceAnnualRegistryDTO dto, Set<DisorderResponseDTO> disorderDtos, Set<ServiceAreaResponseDTO> serviceAreaResponseDTOS, Set<VaccineResponseDTO> vaccineDtos) {
        Set<Disorder> disorders = this.disorderMapper.toEntitySetFromResponse(disorderDtos);
        Set<ServiceArea> serviceAreas = this.serviceAreaMapper.toEntitySetFromResponse(serviceAreaResponseDTOS);
        Set<Vaccine> vaccines = this.vaccineMapper.toEntitySetFromResponse(vaccineDtos);

        entity.setBpc(dto.bpc());
        entity.setDiseases(dto.diseases());
        entity.setAllergies(dto.allergies());
        entity.setContinuousMedication(dto.continuousMedication());
        entity.setFamilyIncome(dto.familyIncome());
        entity.setDisorders(disorders);
        entity.setServiceAreas(serviceAreas);
        entity.setVaccines(vaccines);

        return entity;
    }

    public AnnualRegistryResponseDTO toResponseDTO(AnnualRegistry entity) {
        Set<DisorderResponseDTO> disorderResponseDtos = getDisorderResponseDTOS(entity);
        Set<ServiceAreaResponseDTO> serviceAreaResponseDTOS = getServiceAreaResponseDTOS(entity);
        Set<VaccineResponseDTO> vaccineResponseDtos = getVaccineResponseDTOS(entity);

        return new AnnualRegistryResponseDTO(entity, disorderResponseDtos, serviceAreaResponseDTOS, vaccineResponseDtos);
    }

    private Set<DisorderResponseDTO> getDisorderResponseDTOS(AnnualRegistry entity) {
        Set<DisorderResponseDTO> disorderResponseDtos;
        if (entity.getDisorders() == null) {
            disorderResponseDtos = Set.of();
        } else {
            disorderResponseDtos = entity.getDisorders().stream()
                    .map(DisorderResponseDTO::new)
                    .collect(Collectors.toSet());
        }
        return disorderResponseDtos;
    }

    private Set<ServiceAreaResponseDTO> getServiceAreaResponseDTOS(AnnualRegistry entity) {
        Set<ServiceAreaResponseDTO> serviceAreaResponseDTOS;

        if (entity.getServiceAreas() == null) {
            serviceAreaResponseDTOS = Set.of();
        } else {
            serviceAreaResponseDTOS = entity.getServiceAreas().stream()
                    .map(ServiceAreaResponseDTO::new)
                    .collect(Collectors.toSet());
        }
        return serviceAreaResponseDTOS;
    }

    private Set<VaccineResponseDTO> getVaccineResponseDTOS(AnnualRegistry entity) {
        if (entity.getVaccines() == null) {
            return Set.of();
        }
        return entity.getVaccines().stream()
                .map(vaccine -> new VaccineResponseDTO(vaccine.getId(), vaccine.getName(), false))
                .collect(Collectors.toSet());
    }
}