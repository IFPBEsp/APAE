package br.org.apae.api.patient.domain.repository;

import br.org.apae.api.common.util.LikePattern;
import br.org.apae.api.patient.domain.model.Patient;
import br.org.apae.api.patient.domain.repository.projection.PatientWithAbsenceProjection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PatientRepository extends JpaRepository<Patient, UUID>, JpaSpecificationExecutor<Patient> {
    @Query(value = "SELECT EXISTS(SELECT 1 FROM apae_geral.pacientes WHERE cpf = :cpf OR rg = :rg)", nativeQuery = true)
    boolean existsByCpfOrRg(@Param("cpf") String cpf, @Param("rg") String rg);

    @Query("SELECT DISTINCT p.address.city FROM Patient p WHERE p.address.city IS NOT NULL AND p.address.city <> '' ORDER BY p.address.city ASC")
    List<String> findDistinctCities();

    default Page<PatientWithAbsenceProjection> findPatientsWithAbsences(
            Integer minAbsences,
            String name,
            Pageable pageable
    ) {
        return findPatientsWithAbsencesEscaped(minAbsences, LikePattern.contains(name), pageable);
    }

    @Query("""
      SELECT p as patient,
             COUNT(a) as absenceCount,
             MAX(COALESCE(a.generatedAppointment.overriddenDateTime, a.generatedAppointment.scheduledDateTime)) as lastAbsenceDate
      FROM Patient p
      LEFT JOIN Absence a
          ON a.generatedAppointment.patientId = p.id AND a.isJustified = false
      WHERE LOWER(p.fullName) LIKE LOWER(:name) ESCAPE '\\'
      GROUP BY p.id
      HAVING COUNT(a) >= COALESCE(:minAbsences, 0)
    """)
    Page<PatientWithAbsenceProjection> findPatientsWithAbsencesEscaped(
            @Param("minAbsences") Integer minAbsences,
            @Param("name") String name,
            Pageable pageable
    );

    @Query("""
      SELECT p.id
      FROM Patient p
      JOIN Absence a
          ON a.generatedAppointment.patientId = p.id AND a.isJustified = false
      GROUP BY p.id
      HAVING COUNT(a) >= :minAbsences
    """)
    List<UUID> findPatientIdsWithMinAbsences(@Param("minAbsences") Integer minAbsences);

    @Query("""
      SELECT (
        EXISTS (SELECT 1 FROM AnnualRegistry ar JOIN ar.vaccines v WHERE v.id = :vaccineId)
        OR EXISTS (SELECT 1 FROM Patient p JOIN p.vaccines v WHERE v.id = :vaccineId)
      )
    """)
    boolean isVaccineInUse(@Param("vaccineId") UUID vaccineId);

    @Query("SELECT DISTINCT v.id FROM Patient p JOIN p.vaccines v WHERE p.id = :patientId")
    List<UUID> findVaccineIdsByPatientId(UUID patientId);

    @Query(value = "SELECT * FROM apae_geral.pacientes WHERE id = :id", nativeQuery = true)
    Optional<Patient> findByIdIncludingDeleted(@Param("id") UUID id);
}
