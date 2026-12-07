SET search_path TO apae_geral;

ALTER TABLE pacientes ADD COLUMN is_paciente BOOLEAN NOT NULL DEFAULT TRUE;
