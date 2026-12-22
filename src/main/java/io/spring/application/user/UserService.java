package io.spring.application.user;

import io.micrometer.core.instrument.MeterRegistry;
import io.spring.core.user.User;
import io.spring.core.user.UserRepository;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Valid;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
public class UserService {
  private final UserRepository userRepository;
  private final String defaultImage;
  private final PasswordEncoder passwordEncoder;
  private final MeterRegistry meterRegistry;

  public UserService(
      UserRepository userRepository,
      @Value("${image.default}") String defaultImage,
      PasswordEncoder passwordEncoder,
      MeterRegistry meterRegistry) {
    this.userRepository = userRepository;
    this.defaultImage = defaultImage;
    this.passwordEncoder = passwordEncoder;
    this.meterRegistry = meterRegistry;
  }

  public User createUser(@Valid RegisterParam registerParam) {
    User user =
        new User(
            registerParam.getEmail(),
            registerParam.getUsername(),
            passwordEncoder.encode(registerParam.getPassword()),
            "",
            defaultImage);
    userRepository.save(user);
    meterRegistry.counter("users.registered").increment();
    return user;
  }

  public void updateUser(@Valid UpdateUserCommand command) {
    User user = command.getTargetUser();
    UpdateUserParam updateUserParam = command.getParam();
    user.update(
        updateUserParam.getEmail(),
        updateUserParam.getUsername(),
        updateUserParam.getPassword(),
        updateUserParam.getBio(),
        updateUserParam.getImage());
    userRepository.save(user);
    meterRegistry.counter("users.updated").increment();
  }
}

@Constraint(validatedBy = UpdateUserValidator.class)
@Retention(RetentionPolicy.RUNTIME)
@interface UpdateUserConstraint {

  String message() default "invalid update param";

  Class[] groups() default {};

  Class[] payload() default {};
}

class UpdateUserValidator implements ConstraintValidator<UpdateUserConstraint, UpdateUserCommand> {

  private final UserRepository userRepository;

  UpdateUserValidator(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  @Override
  public boolean isValid(UpdateUserCommand value, ConstraintValidatorContext context) {
    User targetUser = value.getTargetUser();
    boolean isEmailValid =
        isFreeOrOwnedBy(userRepository.findByEmail(value.getParam().getEmail()), targetUser);
    boolean isUsernameValid =
        isFreeOrOwnedBy(userRepository.findByUsername(value.getParam().getUsername()), targetUser);
    if (isEmailValid && isUsernameValid) {
      return true;
    }
    context.disableDefaultConstraintViolation();
    if (!isEmailValid) {
      addViolation(context, "email", "email already exist");
    }
    if (!isUsernameValid) {
      addViolation(context, "username", "username already exist");
    }
    return false;
  }

  private static boolean isFreeOrOwnedBy(Optional<User> existing, User targetUser) {
    return existing.map(user -> user.equals(targetUser)).orElse(true);
  }

  private static void addViolation(
      ConstraintValidatorContext context, String property, String message) {
    context
        .buildConstraintViolationWithTemplate(message)
        .addPropertyNode(property)
        .addConstraintViolation();
  }
}
