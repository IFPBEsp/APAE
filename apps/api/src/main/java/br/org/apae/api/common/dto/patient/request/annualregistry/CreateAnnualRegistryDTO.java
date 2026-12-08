package br.org.apae.api.common.dto.patient.request.annualregistry;

import java.math.BigDecimal;
import java.time.Year;
import java.util.Set;

import br.org.apae.api.common.dto.patient.request.disorder.CreateDisorderDTO;
import br.org.apae.api.common.dto.patient.request.vaccine.CreateVaccineDTO;
import br.org.apae.api.common.dto.servicearea.request.CreateServiceAreaDTO;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreateAnnualRegistryDTO(
                @NotNull @Size(min = 1, max = 50) String bpc,

                String diseases,

                @Size(max = 255) String allergies,

                String continuousMedication,

                @Positive BigDecimal familyIncome,

                @NotNull Year year,

                Set<CreateDisorderDTO> disorders,

                @NotNull
                Set<CreateServiceAreaDTO> serviceArea,

                Set<CreateVaccineDTO> vaccines) {
}