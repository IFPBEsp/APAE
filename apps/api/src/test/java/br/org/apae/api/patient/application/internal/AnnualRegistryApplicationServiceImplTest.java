package br.org.apae.api.patient.application.internal;

import br.org.apae.api.common.dto.patient.request.annualregistry.CreateAnnualRegistryDTO;
import br.org.apae.api.common.dto.patient.request.annualregistry.ReplaceAnnualRegistryDTO;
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
import br.org.apae.api.patient.domain.exceptions.VaccineMismatchException;
import br.org.apae.api.patient.domain.model.AnnualRegistry;
import br.org.apae.api.patient.domain.model.Disorder;
import br.org.apae.api.patient.domain.model.Vaccine;
import br.org.apae.api.patient.domain.repository.AnnualRegistryRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@Tag("patient")
@Tag("unit")
class AnnualRegistryApplicationServiceImplTest {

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

        Set<CreateDisorderDTO> disorderInputs = Set.of();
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

        Set<DisorderResponseDTO> disorderDtos = Set.of();
        Set<ServiceAreaResponseDTO> areaDtos = Set.of(new ServiceAreaResponseDTO(1, "Fisioterapia"));
        Set<VaccineResponseDTO> vaccineDtos = Set.of(new VaccineResponseDTO(vaccineId, "Poliomielite", false));

        AnnualRegistry replaced = new AnnualRegistry(
                registryId, "Não", "Nenhuma", "Poeira", "Nenhum", new BigDecimal("2500.00"),
                2024, patientId, Set.of(), Set.of(new ServiceArea(1, "Fisioterapia")),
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
        when(annualRegistryRepository.save(replaced)).thenReturn(replaced);
        when(annualRegistryMapper.toResponseDTO(replaced)).thenReturn(expectedResponse);

        AnnualRegistryResponseDTO response = annualRegistryService.replaceRegistry(patientId, registryId, dto);

        assertEquals("Poeira", response.allergies());
        assertEquals(vaccineDtos, response.vaccines());
        verify(vaccineService).findVaccines(vaccineInputs);
        verify(annualRegistryRepository).save(replaced);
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
    }
}
