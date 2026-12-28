package br.org.apae.api.appointment.domain.repository;

import br.org.apae.api.appointment.domain.model.GeneratedAppointment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GeneratedAppointmentRepository extends JpaRepository<GeneratedAppointment, UUID> {

    Optional<GeneratedAppointment> findByAppointmentIdAndScheduledDateTime(UUID appointmentId, LocalDateTime dateTime);

    @Modifying
    @Query("DELETE FROM GeneratedAppointment ga " +
        "WHERE ga.appointment.id = :appointmentId " +
        "AND COALESCE(ga.overriddenDateTime, ga.scheduledDateTime) >= :cutoff " +
        "AND (ga.performed IS NULL OR ga.performed = false) " +
        "AND (ga.cancelled IS NULL OR ga.cancelled = false) " +
        "AND NOT EXISTS (SELECT 1 FROM Absence a WHERE a.generatedAppointment = ga)")
    void deleteFutureByAppointmentId(
        @Param("appointmentId") UUID appointmentId,
        @Param("cutoff") LocalDateTime cutoff
    );

    Page<GeneratedAppointment> findByPatientIdAndScheduledDateTimeBetween(
            UUID patientId, LocalDateTime start, LocalDateTime end, Pageable pageable);

    @Query("""
        SELECT g FROM GeneratedAppointment g
        WHERE COALESCE(g.overriddenDateTime, g.scheduledDateTime)
        BETWEEN :start AND :end
    """)
    Page<GeneratedAppointment> listAppointmentsForToday(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            Pageable pageable
    );

    @Query("SELECT CASE WHEN COUNT(g) > 0 THEN true ELSE false END FROM GeneratedAppointment g " +
        "WHERE g.patientId = :patientId " +
        "AND g.appointment.professional.id = :professionalId " +
        "AND FUNCTION('DATE', COALESCE(g.overriddenDateTime, g.scheduledDateTime)) = :date " +
        "AND (g.cancelled IS NULL OR g.cancelled = false) " +
        "AND (:excludeAppointmentId IS NULL OR g.appointment.id <> :excludeAppointmentId)")
    boolean existsConflictForPatientAndProfessional(
        @Param("patientId") UUID patientId,
        @Param("professionalId") UUID professionalId,
        @Param("date") LocalDate date,
        @Param("excludeAppointmentId") UUID excludeAppointmentId
    );

    @Query("SELECT CASE WHEN COUNT(g) > 0 THEN true ELSE false END FROM GeneratedAppointment g " +
        "WHERE g.appointment.professional.id = :professionalId " +
        "AND COALESCE(g.overriddenDateTime, g.scheduledDateTime) = :dateTime " +
        "AND (g.cancelled IS NULL OR g.cancelled = false) " +
        "AND g.id <> :generatedAppointmentId")
    boolean existsConflictForProfessionalAtDateTime(
        @Param("professionalId") UUID professionalId,
        @Param("dateTime") LocalDateTime dateTime,
        @Param("generatedAppointmentId") UUID generatedAppointmentId
    );

    List<GeneratedAppointment> findByAppointmentProfessionalId(UUID professionalId);

    @Modifying
    @Query("DELETE FROM GeneratedAppointment ga WHERE ga.patientId = :patientId AND COALESCE(ga.overriddenDateTime, ga.scheduledDateTime) >= :cutoff AND NOT EXISTS (SELECT 1 FROM Absence a WHERE a.generatedAppointment = ga)")
    void deleteFutureByPatientId(@Param("patientId") UUID patientId, @Param("cutoff") LocalDateTime cutoff);
}
