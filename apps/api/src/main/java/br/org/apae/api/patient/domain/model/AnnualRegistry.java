package br.org.apae.api.patient.domain.model;

import br.org.apae.api.servicearea.domain.model.ServiceArea;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "cadastros_anuais")
public class AnnualRegistry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "bpc", nullable = false)
    private String bpc;

    @Column(name = "doencas")
    private String diseases;

    @Column(name = "alergias")
    private String allergies;

    @Column(name = "medicamentos_continuos")
    private String continuousMedication;

    @Column(name = "renda_familiar")
    private BigDecimal familyIncome;

    @Column(name = "ano", nullable = false)
    private Integer year;

    @Column(name = "paciente_id", nullable = false)
    private UUID patientId;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "cadastro_anual_transtorno", joinColumns = @JoinColumn(name = "cadastro_anual_id"), inverseJoinColumns = @JoinColumn(name = "transtorno_id"))
    private Set<Disorder> disorders = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "cadastro_anual_areas_de_atendimento", joinColumns = @JoinColumn(name = "cadastro_anual_id"), inverseJoinColumns = @JoinColumn(name = "areas_de_atendimento_id"))
    private Set<ServiceArea> serviceAreas = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "cadastro_anual_vacina", joinColumns = @JoinColumn(name = "cadastro_anual_id"), inverseJoinColumns = @JoinColumn(name = "vacina_id"))
    private Set<Vaccine> vaccines = new HashSet<>();

    protected AnnualRegistry() {
    }

    public AnnualRegistry(String bpc, String diseases, String continuousMedication, BigDecimal familyIncome, int year, UUID patientId,
                          Set<Disorder> disorders, Set<ServiceArea> serviceAreas) {
        this(bpc, diseases, null, continuousMedication, familyIncome, year, patientId, disorders, serviceAreas, Set.of());
    }

    public AnnualRegistry(String bpc, String diseases, String allergies, String continuousMedication, BigDecimal familyIncome, int year, UUID patientId,
                          Set<Disorder> disorders, Set<ServiceArea> serviceAreas, Set<Vaccine> vaccines) {
        this.bpc = bpc;
        this.diseases = normalizeOptionalText(diseases);
        this.allergies = normalizeOptionalText(allergies);
        this.continuousMedication = continuousMedication;
        this.familyIncome = familyIncome;
        this.year = year;
        this.patientId = patientId;
        this.disorders = disorders;
        this.serviceAreas = serviceAreas;
        this.vaccines = vaccines != null ? new HashSet<>(vaccines) : new HashSet<>();
    }

    public AnnualRegistry(UUID id, String bpc, String diseases, String continuousMedication, BigDecimal familyIncome, int year, UUID patientId,
                          Set<Disorder> disorders, Set<ServiceArea> serviceAreas) {
        this(id, bpc, diseases, null, continuousMedication, familyIncome, year, patientId, disorders, serviceAreas, Set.of());
    }

    public AnnualRegistry(UUID id, String bpc, String diseases, String allergies, String continuousMedication, BigDecimal familyIncome, int year, UUID patientId,
                          Set<Disorder> disorders, Set<ServiceArea> serviceAreas, Set<Vaccine> vaccines) {
        this.id = id;
        this.bpc = bpc;
        this.diseases = normalizeOptionalText(diseases);
        this.allergies = normalizeOptionalText(allergies);
        this.continuousMedication = continuousMedication;
        this.familyIncome = familyIncome;
        this.year = year;
        this.patientId = patientId;
        this.disorders = disorders;
        this.serviceAreas = serviceAreas;
        this.vaccines = vaccines != null ? new HashSet<>(vaccines) : new HashSet<>();
    }

    public UUID getId() { return id; }
    public String getBpc() { return bpc; }
    public String getDiseases() { return diseases; }
    public String getAllergies() { return allergies; }
    public String getContinuousMedication() { return continuousMedication; }
    public BigDecimal getFamilyIncome() { return familyIncome; }
    public Integer getYear() { return year; }
    public UUID getPatientId() { return patientId; }

    public Set<ServiceArea> getServiceAreas() {
        return serviceAreas;
    }
    public Set<Disorder> getDisorders() { return Collections.unmodifiableSet(disorders); }
    public Set<Vaccine> getVaccines() { return Collections.unmodifiableSet(vaccines); }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AnnualRegistry that = (AnnualRegistry) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }
    public void setBpc(String bpc) { this.bpc = bpc; }
    public void setDiseases(String diseases) { this.diseases = normalizeOptionalText(diseases); }
    public void setAllergies(String allergies) { this.allergies = normalizeOptionalText(allergies); }

    private static String normalizeOptionalText(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
    public void setContinuousMedication(String continuousMedication) { this.continuousMedication = continuousMedication; }
    public void setFamilyIncome(BigDecimal familyIncome) { this.familyIncome = familyIncome; }
    public void setYear(Integer year) { this.year = year; }
    public void setDisorders(Set<Disorder> disorders) { this.disorders = disorders; }
    public void setServiceAreas(Set<ServiceArea> serviceAreas) {
        this.serviceAreas = serviceAreas;
    }
    public void setVaccines(Set<Vaccine> vaccines) {
        this.vaccines = vaccines != null ? new HashSet<>(vaccines) : new HashSet<>();
    }
}