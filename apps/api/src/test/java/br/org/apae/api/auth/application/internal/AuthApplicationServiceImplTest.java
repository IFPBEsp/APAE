package br.org.apae.api.auth.application.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import br.org.apae.api.auth.domain.exceptions.AuthenticationException;
import br.org.apae.api.auth.domain.exceptions.InvalidPasswordException;
import br.org.apae.api.auth.domain.interfaces.TokenProvider;
import br.org.apae.api.auth.domain.model.PasswordRecoveryToken;
import br.org.apae.api.auth.domain.model.User;
import br.org.apae.api.auth.domain.model.UserRole;
import br.org.apae.api.auth.domain.repository.PasswordRecoveryTokenRepository;
import br.org.apae.api.common.dto.auth.request.PasswordRecoveryRequestDTO;
import br.org.apae.api.common.dto.auth.request.PasswordResetDTO;
import br.org.apae.api.common.dto.auth.request.SignInDTO;
import br.org.apae.api.common.dto.auth.response.TokenResponseDTO;
import br.org.apae.api.notification.domain.interfaces.EmailSender;
import br.org.apae.api.notification.domain.model.EmailMessage;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthApplicationServiceImpl")
class AuthApplicationServiceImplTest {

  private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
  private static final Instant REQUESTED_AT = Instant.parse("2024-01-15T12:00:00Z");
  private static final Instant EXPIRATION_INSTANT = Instant.parse("2024-01-15T12:30:00Z");
  private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2024, 1, 15, 9, 30);

  private static final String RESET_PASSWORD_URL = "http://localhost:3000/apae-geral/auth/reset-password";
  private static final String USER_EMAIL = "usuario@apae.org.br";
  private static final String RAW_TOKEN = "token-bruto-recuperacao-123";
  private static final String NEW_PASSWORD = "new-password";
  private static final PasswordResetDTO CLOCK_RESET = new PasswordResetDTO("recovery-token", NEW_PASSWORD, NEW_PASSWORD);
  private static final Pattern TOKEN_LINK_PATTERN = Pattern.compile("\\?token=([^\\s]+)");

  @Mock
  private UserService userService;

  @Mock
  private PasswordEncoder passwordEncoder;

  @Mock
  private AuthenticationConfiguration authenticationConfiguration;

  @Mock
  private AuthenticationManager authenticationManager;

  @Mock
  private TokenProvider tokenProvider;

  @Mock
  private PasswordRecoveryTokenRepository passwordRecoveryTokenRepository;

  @Mock
  private EmailSender emailSender;

  private User createUser() {
    return User.createAuthenticatedUser(
        USER_EMAIL,
        "senha-atual-codificada",
        "123.456.789-00",
        "Usuário Teste",
        UserRole.APAE_GERAL);
  }

  private PasswordRecoveryToken createToken(User user, LocalDateTime expiresAt) {
    return new PasswordRecoveryToken(sha256(RAW_TOKEN), user, expiresAt);
  }

  private PasswordRecoveryToken storedToken(User user) {
    PasswordRecoveryToken token = new PasswordRecoveryToken("token-hash", user, EXPIRES_AT);
    when(passwordRecoveryTokenRepository.findByTokenHash(any())).thenReturn(Optional.of(token));
    return token;
  }

  private AuthApplicationServiceImpl serviceAt(Instant instant) {
    AuthApplicationServiceImpl service = new AuthApplicationServiceImpl(
        userService,
        passwordEncoder,
        authenticationConfiguration,
        tokenProvider,
        passwordRecoveryTokenRepository,
        emailSender,
        Clock.fixed(instant, ZONE));
    ReflectionTestUtils.setField(service, "resetPasswordUrl", RESET_PASSWORD_URL);
    return service;
  }

  private void assertNoUserOrTokenSaved() {
    verify(userService, never()).save(any(User.class));
    verify(passwordRecoveryTokenRepository, never()).save(any(PasswordRecoveryToken.class));
  }

  private static String sha256(String value) {
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      byte[] hashBytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(hashBytes);
    } catch (Exception e) {
      throw new IllegalStateException("Falha ao calcular SHA-256 no teste", e);
    }
  }

  private static String extractTokenFromBody(String body) {
    Matcher matcher = TOKEN_LINK_PATTERN.matcher(body);
    assertTrue(matcher.find(), "O corpo do e-mail deve conter o link com ?token=");
    return matcher.group(1);
  }

  @Nested
  @DisplayName("Login")
  class SignInTests {

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    @DisplayName("Usuário ativo sem senha cadastrada recebe credenciais inválidas")
    void shouldRejectActiveUserWithoutConfiguredPassword(String storedPassword) {
      User user = User.createAuthenticatedUser(USER_EMAIL, storedPassword, "123.456.789-00", "Usuário Teste",
          UserRole.APAE_GERAL);
      when(userService.findUserByUsername(USER_EMAIL)).thenReturn(user);

      InvalidPasswordException exception = assertThrows(InvalidPasswordException.class,
          () -> serviceAt(REQUESTED_AT).signIn(new SignInDTO(USER_EMAIL, "senha")));

      assertEquals("E-mail ou senha incorretos", exception.getMessage());
      verifyNoInteractions(passwordEncoder, authenticationConfiguration, authenticationManager, tokenProvider);
    }

    @Test
    @DisplayName("Usuário ativo com senha incorreta recebe credenciais inválidas")
    void shouldRejectActiveUserWithIncorrectPassword() {
      User user = createUser();
      when(userService.findUserByUsername(USER_EMAIL)).thenReturn(user);
      when(passwordEncoder.matches("senha-incorreta", user.getPassword())).thenReturn(false);

      InvalidPasswordException exception = assertThrows(InvalidPasswordException.class,
          () -> serviceAt(REQUESTED_AT).signIn(new SignInDTO(USER_EMAIL, "senha-incorreta")));

      assertEquals("E-mail ou senha incorretos", exception.getMessage());
      verifyNoInteractions(authenticationConfiguration, authenticationManager, tokenProvider);
    }

    @ParameterizedTest
    @ValueSource(strings = {"senha-correta", "senha-incorreta"})
    @DisplayName("Usuário inativo recebe credenciais inválidas com qualquer senha")
    void shouldRejectInactiveUserRegardlessOfPassword(String password) {
      String hash = new BCryptPasswordEncoder().encode("senha-correta");
      User user = User.createAuthenticatedUser(USER_EMAIL, hash, "123.456.789-00", "Usuário Teste", UserRole.APAE_GERAL);
      ReflectionTestUtils.setField(user, "active", false);
      when(userService.findUserByUsername(USER_EMAIL)).thenReturn(user);

      InvalidPasswordException exception = assertThrows(InvalidPasswordException.class,
          () -> serviceAt(REQUESTED_AT).signIn(new SignInDTO(USER_EMAIL, password)));

      assertEquals("E-mail ou senha incorretos", exception.getMessage());
      verifyNoInteractions(passwordEncoder, authenticationConfiguration, authenticationManager, tokenProvider);
    }

    @Test
    @DisplayName("Usuário ativo com senha correta recebe token e papel")
    void shouldSignInActiveUserWithCorrectPassword() throws Exception {
      User user = createUser();
      when(userService.findUserByUsername(USER_EMAIL)).thenReturn(user);
      when(passwordEncoder.matches("senha-correta", user.getPassword())).thenReturn(true);
      when(authenticationConfiguration.getAuthenticationManager()).thenReturn(authenticationManager);
      when(authenticationManager.authenticate(any())).thenReturn(
          UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities()));
      when(tokenProvider.generateToken(user)).thenReturn("token");

      TokenResponseDTO response = serviceAt(REQUESTED_AT).signIn(new SignInDTO(USER_EMAIL, "senha-correta"));

      assertEquals(new TokenResponseDTO("token", UserRole.APAE_GERAL.name()), response);
    }
  }

  @Nested
  @DisplayName("Solicitação de recuperação de senha")
  class RequestPasswordRecoveryTests {

    @Test
    @DisplayName("Não deve criar token nem enviar e-mail quando o e-mail não estiver cadastrado")
    void shouldDoNothingWhenEmailIsNotRegistered() {
      when(userService.findUserByEmail("nao-cadastrado@apae.org.br")).thenReturn(Optional.empty());

      serviceAt(REQUESTED_AT).requestPasswordRecovery(
          new PasswordRecoveryRequestDTO("nao-cadastrado@apae.org.br"));

      verify(passwordRecoveryTokenRepository, never()).save(any(PasswordRecoveryToken.class));
      verify(emailSender, never()).send(any(EmailMessage.class));
    }

    @Test
    @DisplayName("Deve salvar hash SHA-256 do token com validade de 30 minutos e enviar token bruto por e-mail")
    void shouldSaveTokenHashWith30MinutesExpirationAndSendRawTokenByEmail() {
      User user = createUser();
      when(userService.findUserByEmail(USER_EMAIL)).thenReturn(Optional.of(user));

      serviceAt(REQUESTED_AT).requestPasswordRecovery(new PasswordRecoveryRequestDTO(USER_EMAIL));

      ArgumentCaptor<PasswordRecoveryToken> tokenCaptor = ArgumentCaptor.forClass(PasswordRecoveryToken.class);
      verify(passwordRecoveryTokenRepository).save(tokenCaptor.capture());

      ArgumentCaptor<EmailMessage> emailCaptor = ArgumentCaptor.forClass(EmailMessage.class);
      verify(emailSender).send(emailCaptor.capture());

      PasswordRecoveryToken savedToken = tokenCaptor.getValue();
      EmailMessage sentEmail = emailCaptor.getValue();

      assertEquals(List.of(USER_EMAIL), sentEmail.getTo());
      assertEquals("Recuperação de senha", sentEmail.getSubject());
      assertTrue(sentEmail.getBody().contains(RESET_PASSWORD_URL + "?token="));

      String rawTokenSent = extractTokenFromBody(sentEmail.getBody());
      assertFalse(rawTokenSent.isBlank());
      assertNotEquals(rawTokenSent, savedToken.getTokenHash());
      assertEquals(sha256(rawTokenSent), savedToken.getTokenHash());
      assertEquals(user, savedToken.getUser());
      assertFalse(savedToken.isUsed());
      assertEquals(EXPIRES_AT, savedToken.getExpiresAt());
    }
  }

  @Nested
  @DisplayName("Redefinição de senha")
  class ResetPasswordTests {

    @Test
    @DisplayName("Deve codificar a nova senha, salvar o usuário e marcar o token como usado")
    void shouldEncodePasswordSaveUserAndMarkTokenAsUsedWhenResetIsValid() {
      User user = createUser();
      PasswordRecoveryToken recoveryToken = createToken(user, EXPIRES_AT);

      when(passwordRecoveryTokenRepository.findByTokenHash(sha256(RAW_TOKEN)))
          .thenReturn(Optional.of(recoveryToken));
      when(passwordEncoder.encode("novaSenha123")).thenReturn("nova-senha-codificada");

      serviceAt(REQUESTED_AT).resetPassword(
          new PasswordResetDTO(RAW_TOKEN, "novaSenha123", "novaSenha123"));

      verify(passwordEncoder).encode("novaSenha123");
      assertEquals("nova-senha-codificada", user.getPassword());
      assertFalse(user.isFirstAccess());
      verify(userService).save(user);

      assertTrue(recoveryToken.isUsed());
      assertNotNull(recoveryToken.getUsedAt());
      verify(passwordRecoveryTokenRepository).save(recoveryToken);
    }

    @ParameterizedTest
    @ValueSource(longs = {-1, 0})
    @DisplayName("Deve aceitar a redefinição antes e no instante exato da expiração")
    void acceptsRecoveryTokenBeforeAndAtExpiration(long nanosFromExpiration) {
      User user = createUser();
      PasswordRecoveryToken token = storedToken(user);
      when(passwordEncoder.encode(NEW_PASSWORD)).thenReturn("new-password-hash");

      serviceAt(EXPIRATION_INSTANT.plusNanos(nanosFromExpiration)).resetPassword(CLOCK_RESET);

      assertEquals("new-password-hash", user.getPassword());
      assertTrue(token.isUsed());
      verify(userService).save(user);
      verify(passwordRecoveryTokenRepository).save(token);
    }

    @Test
    @DisplayName("Deve recusar a redefinição quando as senhas não coincidirem")
    void shouldRejectWhenPasswordsDoNotMatch() {
      PasswordResetDTO dto = new PasswordResetDTO(RAW_TOKEN, "novaSenha123", "senhaDiferente");

      AuthenticationException exception = assertThrows(
          AuthenticationException.class,
          () -> serviceAt(REQUESTED_AT).resetPassword(dto));

      assertEquals("As senhas não coincidem.", exception.getMessage());
      verify(passwordRecoveryTokenRepository, never()).findByTokenHash(any());
      verify(passwordEncoder, never()).encode(any());
      assertNoUserOrTokenSaved();
    }

    @Test
    @DisplayName("Deve recusar a redefinição quando o token não existir")
    void shouldRejectWhenTokenDoesNotExist() {
      when(passwordRecoveryTokenRepository.findByTokenHash(sha256(RAW_TOKEN)))
          .thenReturn(Optional.empty());

      PasswordResetDTO dto = new PasswordResetDTO(RAW_TOKEN, "novaSenha123", "novaSenha123");

      AuthenticationException exception = assertThrows(
          AuthenticationException.class,
          () -> serviceAt(REQUESTED_AT).resetPassword(dto));

      assertEquals("Token inválido.", exception.getMessage());
      verify(passwordEncoder, never()).encode(any());
      assertNoUserOrTokenSaved();
    }

    @Test
    @DisplayName("Deve recusar a redefinição quando o token já tiver sido usado")
    void shouldRejectWhenTokenIsAlreadyUsed() {
      User user = createUser();
      PasswordRecoveryToken recoveryToken = createToken(user, EXPIRES_AT);
      recoveryToken.markAsUsed();

      when(passwordRecoveryTokenRepository.findByTokenHash(sha256(RAW_TOKEN)))
          .thenReturn(Optional.of(recoveryToken));

      PasswordResetDTO dto = new PasswordResetDTO(RAW_TOKEN, "novaSenha123", "novaSenha123");

      AuthenticationException exception = assertThrows(
          AuthenticationException.class,
          () -> serviceAt(REQUESTED_AT).resetPassword(dto));

      assertEquals("Token já utilizado.", exception.getMessage());
      verify(passwordEncoder, never()).encode(any());
      assertNoUserOrTokenSaved();
    }

    @Test
    @DisplayName("Deve recusar a redefinição quando o token estiver expirado")
    void shouldRejectWhenTokenIsExpired() {
      User user = createUser();
      PasswordRecoveryToken recoveryToken = createToken(user, EXPIRES_AT);

      when(passwordRecoveryTokenRepository.findByTokenHash(sha256(RAW_TOKEN)))
          .thenReturn(Optional.of(recoveryToken));

      PasswordResetDTO dto = new PasswordResetDTO(RAW_TOKEN, "novaSenha123", "novaSenha123");

      AuthenticationException exception = assertThrows(
          AuthenticationException.class,
          () -> serviceAt(EXPIRATION_INSTANT.plusNanos(1)).resetPassword(dto));

      assertEquals("Token expirado.", exception.getMessage());
      assertFalse(recoveryToken.isUsed());
      verifyNoInteractions(passwordEncoder, userService);
      assertNoUserOrTokenSaved();
    }

    @Test
    @DisplayName("Deve recusar a segunda tentativa de redefinição com o mesmo token")
    void shouldRejectSecondResetAttemptWithSameToken() {
      User user = createUser();
      PasswordRecoveryToken recoveryToken = createToken(user, EXPIRES_AT);
      PasswordResetDTO dto = new PasswordResetDTO(RAW_TOKEN, "novaSenha123", "novaSenha123");

      when(passwordRecoveryTokenRepository.findByTokenHash(sha256(RAW_TOKEN)))
          .thenReturn(Optional.of(recoveryToken));
      when(passwordEncoder.encode("novaSenha123")).thenReturn("nova-senha-codificada");

      serviceAt(REQUESTED_AT).resetPassword(dto);
      clearInvocations(userService, passwordRecoveryTokenRepository, passwordEncoder);

      AuthenticationException exception = assertThrows(
          AuthenticationException.class,
          () -> serviceAt(REQUESTED_AT).resetPassword(dto));

      assertEquals("Token já utilizado.", exception.getMessage());
      verify(passwordEncoder, never()).encode(any());
      assertNoUserOrTokenSaved();
    }
  }
}
