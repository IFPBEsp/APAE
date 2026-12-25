package br.org.apae.api.servicearea.domain.exceptions;

public class ServiceAreaInUseException extends RuntimeException {
    public ServiceAreaInUseException() {
        super("Não é possível excluir esta área de atendimento, pois ela está vinculada a um ou mais profissionais ou registros anuais.");
    }
}
