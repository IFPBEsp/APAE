SET search_path TO apae_geral;

ALTER TABLE cadastros_anuais ADD COLUMN alergias VARCHAR(255);

CREATE TABLE cadastro_anual_vacina (
    cadastro_anual_id UUID NOT NULL,
    vacina_id UUID NOT NULL,
    PRIMARY KEY (cadastro_anual_id, vacina_id),
    CONSTRAINT fk_cadastro_anual_vacina_cadastro_anual
        FOREIGN KEY (cadastro_anual_id) REFERENCES cadastros_anuais (id)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_cadastro_anual_vacina_vacina
        FOREIGN KEY (vacina_id) REFERENCES vacinas (id)
        ON UPDATE CASCADE
);

UPDATE cadastros_anuais ca
SET alergias = NULLIF(BTRIM(p.alergias), '')
FROM pacientes p
WHERE ca.paciente_id = p.id
  AND p.alergias IS NOT NULL;

INSERT INTO cadastro_anual_vacina (cadastro_anual_id, vacina_id)
SELECT ca.id, pv.vacina_id
FROM cadastros_anuais ca
INNER JOIN paciente_vacina pv ON pv.paciente_id = ca.paciente_id
ON CONFLICT DO NOTHING;
