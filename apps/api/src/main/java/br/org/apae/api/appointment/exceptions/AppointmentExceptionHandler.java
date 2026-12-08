package br.org.apae.api.appointment.exceptions;

import br.org.apae.api.appointment.domain.exceptions.AbsenceAlreadyRegisteredException;
import br.org.apae.api.appointment.domain.exceptions.AbsenceNotFoundException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentAlreadyCancelledException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentConflictException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentInactiveException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentNotFoundException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentStateConflictException;
import br.org.apae.api.appointment.domain.exceptions.ProfessionalUnavailableException;
import br.org.apae.api.common.exceptions.types.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@ControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AppointmentExceptionHandler {

  @ExceptionHandler(AppointmentNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleAppointmentNotFound(
          AppointmentNotFoundException ex,
          HttpServletRequest request) {

    ErrorResponse error = new ErrorResponse(
            HttpStatus.NOT_FOUND.value(),
            HttpStatus.NOT_FOUND.getReasonPhrase(),
            ex.getMessage(),
            request.getRequestURI());

    return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(AbsenceNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleAbsenceNotFound(
          AbsenceNotFoundException ex,
          HttpServletRequest request) {

    ErrorResponse error = new ErrorResponse(
            HttpStatus.NOT_FOUND.value(),
            HttpStatus.NOT_FOUND.getReasonPhrase(),
            ex.getMessage(),
            request.getRequestURI());

    return new ResponseEntity<>(error, HttpStatus.NOT_FOUND);
  }

  @ExceptionHandler(AbsenceAlreadyRegisteredException.class)
  public ResponseEntity<ErrorResponse> handleAbsenceAlreadyRegistered(
          AbsenceAlreadyRegisteredException ex,
          HttpServletRequest request) {

    ErrorResponse error = new ErrorResponse(
            HttpStatus.CONFLICT.value(),
            HttpStatus.CONFLICT.getReasonPhrase(),
            ex.getMessage(),
            request.getRequestURI());

    return new ResponseEntity<>(error, HttpStatus.CONFLICT);
  }

  @ExceptionHandler(AppointmentInactiveException.class)
  public ResponseEntity<ErrorResponse> handleAppointmentInactive(
          AppointmentInactiveException ex,
          HttpServletRequest request) {

    ErrorResponse error = new ErrorResponse(
            HttpStatus.CONFLICT.value(),
            HttpStatus.CONFLICT.getReasonPhrase(),
            ex.getMessage(),
            request.getRequestURI());

    return new ResponseEntity<>(error, HttpStatus.CONFLICT);
  }

  @ExceptionHandler(AppointmentAlreadyCancelledException.class)
  public ResponseEntity<ErrorResponse> handleAppointmentAlreadyCancelled(
          AppointmentAlreadyCancelledException ex,
          HttpServletRequest request) {

    ErrorResponse error = new ErrorResponse(
            HttpStatus.BAD_REQUEST.value(),
            HttpStatus.BAD_REQUEST.getReasonPhrase(),
            ex.getMessage(),
            request.getRequestURI());

    return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(AppointmentStateConflictException.class)
  public ResponseEntity<ErrorResponse> handleAppointmentStateConflict(
          AppointmentStateConflictException ex,
          HttpServletRequest request) {
    ErrorResponse error = new ErrorResponse(
            HttpStatus.CONFLICT.value(),
            HttpStatus.CONFLICT.getReasonPhrase(),
            ex.getMessage(),
            request.getRequestURI());
    return new ResponseEntity<>(error, HttpStatus.CONFLICT);
  }

  @ExceptionHandler(ProfessionalUnavailableException.class)
  public ResponseEntity<ErrorResponse> handleProfessionalUnavailable(
          ProfessionalUnavailableException ex,
          HttpServletRequest request) {

    ErrorResponse error = new ErrorResponse(
            HttpStatus.CONFLICT.value(),
            HttpStatus.CONFLICT.getReasonPhrase(),
            ex.getMessage(),
            request.getRequestURI());

    return new ResponseEntity<>(error, HttpStatus.CONFLICT);
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ErrorResponse> handleHttpMessageNotReadable(
          HttpMessageNotReadableException ex,
          HttpServletRequest request) {

    ErrorResponse error = new ErrorResponse(
            HttpStatus.BAD_REQUEST.value(),
            HttpStatus.BAD_REQUEST.getReasonPhrase(),
            ex.getMessage(),
            request.getRequestURI());

    return new ResponseEntity<>(error, HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(AppointmentConflictException.class)
  public ResponseEntity<ErrorResponse> handleAppointmentConflictException(
          AppointmentConflictException ex,
          HttpServletRequest request) {

    ErrorResponse errorResponse = new ErrorResponse(
            HttpStatus.CONFLICT.value(),
            HttpStatus.CONFLICT.getReasonPhrase(),
            ex.getMessage(),
            request.getRequestURI()
    );

    return new ResponseEntity<>(errorResponse, HttpStatus.CONFLICT);
  }
}
