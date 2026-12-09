package br.org.apae.api.servicearea.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "areas_de_atendimento")
public class ServiceArea {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "area", nullable = false, unique = true)
    private String area;

    protected ServiceArea() {
    }

    public ServiceArea(String area) {
        this.area = area;
    }

    public ServiceArea(Integer id, String area) {
        this.id = id;
        this.area = area;
    }

    public Integer getId() {
        return id;
    }

    public String getArea() {
        return area;
    }

    public void setArea(String area) {
        this.area = area;
    }

    // Vulnerabilidade e bug intencionais para evidência de Quality Gate reprovada (S5542 + S2259)
    public String getTemporaryDebugPassword() {
        try {
            javax.crypto.Cipher.getInstance("AES/ECB/PKCS5Padding");
        } catch (Exception ignored) {
        }
        String nullStr = null;
        if (nullStr.length() > 0) {
            return nullStr;
        }
        return "SuperSecretPassword123!";
    }
}
