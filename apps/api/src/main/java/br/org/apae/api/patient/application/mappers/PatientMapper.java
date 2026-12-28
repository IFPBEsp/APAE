package br.org.apae.api.patient.application.mappers;

import br.org.apae.api.address.application.mapper.AddressMapper;
import br.org.apae.api.address.domain.model.Address;
import br.org.apae.api.common.dto.address.AddressResponseDTO;
import br.org.apae.api.common.dto.patient.request.patient.CreatePatientDTO;
import br.org.apae.api.common.dto.patient.request.patient.UpdatePatientDTO;
import br.org.apae.api.common.dto.patient.response.guardian.GuardianResponseDTO;
import br.org.apae.api.common.dto.patient.response.parent.ParentResponseDTO;
import br.org.apae.api.common.dto.patient.response.patient.PatientResponseDTO;
import br.org.apae.api.common.dto.patient.response.patient.PatientSummaryResponseDTO;
import br.org.apae.api.patient.domain.model.Patient;
import br.org.apae.api.patient.domain.model.patient.BirthRecord;
import br.org.apae.api.patient.domain.model.patient.Identification;
import br.org.apae.api.patient.domain.model.patient.PersonalInfo;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

@Component
public class PatientMapper {

        private final AddressMapper addressMapper;

        public PatientMapper(AddressMapper addressMapper) {
                this.addressMapper = addressMapper;
        }

        public Patient toEntity(CreatePatientDTO dto) {

                Address address = addressMapper.toEntity(dto.address());

                PersonalInfo personalInfo = new PersonalInfo(
                                dto.fullName(),
                                dto.nationality(),
                                dto.birthDate(),
                                dto.contact(),
                                null,
                                dto.isStudent(),
                                dto.isPatient() == null || dto.isPatient());

                BirthRecord birthRecord = new BirthRecord(
                                dto.birthCertificateNumber(),
                                dto.registryOffice(),
                                dto.fls(),
                                dto.book(),
                                dto.registrationDate());

                Identification identification = new Identification(
                                dto.rg(),
                                dto.cpf(),
                                dto.cns(),
                                dto.nis(),
                                dto.issueDate(),
                                dto.issuingAgency());

                return new Patient(personalInfo, birthRecord, identification, address, Set.of());
        }

        public Patient updateEntityFromDto(Patient patient, UpdatePatientDTO dto) {

                Address address = addressMapper.toEntity(dto.address());

                PersonalInfo personalInfo = new PersonalInfo(
                                dto.fullName(),
                                dto.nationality(),
                                dto.birthDate(),
                                dto.contact(),
                                patient.getAllergies(),
                                dto.isStudent(),
                                dto.isPatient() != null ? dto.isPatient() : patient.isPatient());

                BirthRecord birthRecord = new BirthRecord(
                                dto.birthCertificateNumber(),
                                dto.registryOffice(),
                                dto.fls(),
                                dto.book(),
                                patient.getRegistrationDate());

                Identification identification = new Identification(
                                dto.rg(),
                                dto.cpf(),
                                dto.cns(),
                                dto.nis(),
                                dto.issueDate(),
                                dto.issuingAgency());

                return new Patient(patient.getId(), personalInfo, birthRecord, identification, address, patient.getVaccines());
        }

        public PatientSummaryResponseDTO toSummaryResponseDTO(Patient patient, String photoUrl) {
                AddressResponseDTO addressResponseDTO = new AddressResponseDTO(patient.getAddress());

                return new PatientSummaryResponseDTO(patient, addressResponseDTO,  photoUrl);
        }

        public PatientResponseDTO toResponseDTO(Patient patient, GuardianResponseDTO guardianResponseDTO,
                        List<ParentResponseDTO> parentResponseDTOs, String photoUrl) {
                AddressResponseDTO addressResponseDTO = new AddressResponseDTO(patient.getAddress());

                return new PatientResponseDTO(patient, addressResponseDTO, guardianResponseDTO, parentResponseDTOs,
                                photoUrl);
        }
}
