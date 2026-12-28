package br.org.apae.api.patient.domain.repository;

import br.org.apae.api.appointment.domain.model.Absence;
import br.org.apae.api.common.util.LikePattern;
import br.org.apae.api.patient.domain.model.AnnualRegistry;
import br.org.apae.api.patient.domain.model.Disorder;
import br.org.apae.api.patient.domain.model.Patient;
import br.org.apae.api.servicearea.domain.model.ServiceArea;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PatientSpecification {
    private static final String PATIENT_ID = "patientId";

    public static final int INACTIVE_ABSENCE_THRESHOLD = 3;

    public static Specification<Patient> filterBy(Map<String, String> filters) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            filters.forEach((key, value) -> {
                if (value != null && !value.isBlank()) {
                    switch (key) {
                        case "name":
                            predicates.add(containsIgnoreCase(criteriaBuilder, root.get("fullName"), value));
                            break;

                        case "isPatient":
                            predicates.add(criteriaBuilder.equal(root.get("isPatient"), Boolean.parseBoolean(value.trim())));
                            break;

                        case "isStudent":
                            predicates.add(criteriaBuilder.equal(root.get("isStudent"), Boolean.parseBoolean(value.trim())));
                            break;

                        case "city":
                            predicates.add(containsIgnoreCase(criteriaBuilder, root.get("address").get("city"), value));
                            break;
                        case "year":
                            try {
                                Integer anoValor = Integer.parseInt(value);

                                Subquery<UUID> anoSubQuery = query.subquery(UUID.class);
                                Root<AnnualRegistry> anoRoot = anoSubQuery.from(AnnualRegistry.class);

                                anoSubQuery.select(anoRoot.get(PATIENT_ID))
                                        .where(
                                                criteriaBuilder.equal(anoRoot.get("year"), anoValor)
                                        );

                                predicates.add(root.get("id").in(anoSubQuery));
                            } catch (NumberFormatException ignored) {
                            }
                            break;

                        case "disorder":
                            Subquery<UUID> transtornoSubQuery = query.subquery(UUID.class);
                            Root<AnnualRegistry> transtornoRoot = transtornoSubQuery.from(AnnualRegistry.class);
                            Join<AnnualRegistry, Disorder> disorderJoin = transtornoRoot.join("disorders");
                            transtornoSubQuery.select(transtornoRoot.get(PATIENT_ID))
                                    .where(
                                            containsIgnoreCase(criteriaBuilder, disorderJoin.get("name"), value)
                                    );
                            predicates.add(root.get("id").in(transtornoSubQuery));
                            break;

                        case "treatmentType":
                            Subquery<UUID> tipoSubQuery = query.subquery(UUID.class);
                            Root<AnnualRegistry> tipoRoot = tipoSubQuery.from(AnnualRegistry.class);
                            Join<AnnualRegistry, ServiceArea> serviceAreaJoin = tipoRoot.join("serviceAreas");
                            tipoSubQuery.select(tipoRoot.get(PATIENT_ID))
                                    .where(containsIgnoreCase(criteriaBuilder, serviceAreaJoin.get("area"), value));

                            predicates.add(root.get("id").in(tipoSubQuery));
                            break;

                        case "status":
                            String status = value.trim().toLowerCase();
                            if (!status.equals("active") && !status.equals("inactive")) {
                                break;
                            }

                            Subquery<UUID> inactiveSubQuery = query.subquery(UUID.class);
                            Root<Absence> absenceRoot = inactiveSubQuery.from(Absence.class);
                            inactiveSubQuery.select(absenceRoot.get("generatedAppointment").get(PATIENT_ID))
                                    .where(criteriaBuilder.isFalse(absenceRoot.get("isJustified")))
                                    .groupBy(absenceRoot.get("generatedAppointment").get(PATIENT_ID))
                                    .having(criteriaBuilder.greaterThanOrEqualTo(
                                            criteriaBuilder.count(absenceRoot), (long) INACTIVE_ABSENCE_THRESHOLD));

                            if (status.equals("inactive")) {
                                predicates.add(root.get("id").in(inactiveSubQuery));
                            } else {
                                predicates.add(criteriaBuilder.not(root.get("id").in(inactiveSubQuery)));
                            }
                            break;

                        default:
                            break;
                    }
                }
            });

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static Predicate containsIgnoreCase(CriteriaBuilder criteriaBuilder, Expression<String> expression, String value) {
        return criteriaBuilder.like(
                criteriaBuilder.lower(expression),
                LikePattern.contains(value.toLowerCase()),
                LikePattern.ESCAPE_CHARACTER
        );
    }
}
