package com.visualpathit.account.validator;

import com.visualpathit.account.model.User;
import com.visualpathit.account.service.UserService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.validation.Errors;
import org.springframework.validation.ValidationUtils;
import org.springframework.validation.Validator;

@Component
public class UserValidator implements Validator {
    @Autowired
    private UserService userService;

    @Override
    public boolean supports(Class<?> aClass) {
        return User.class.equals(aClass);
    }

    @Override
    public void validate(Object o, Errors errors) {
        User user = (User) o;

        if (user.getUsername() == null || !user.getUsername().matches("[A-Za-z0-9_.-]{6,32}")) {
            errors.rejectValue("username", "Size.userForm.username");
        }
        if (user.getUserEmail() == null || !user.getUserEmail().matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") || user.getUserEmail().length() > 255) {
            errors.rejectValue("userEmail", "NotEmpty");
        }

        ValidationUtils.rejectIfEmptyOrWhitespace(errors, "username", "NotEmpty");
        if (java.util.Objects.toString(user.getUsername(), "").length() < 6 || java.util.Objects.toString(user.getUsername(), "").length() > 32) {
            errors.rejectValue("username", "Size.userForm.username");
        }
        if (userService.findByUsername(user.getUsername()) != null) {
            errors.rejectValue("username", "Duplicate.userForm.username");
        }

        ValidationUtils.rejectIfEmptyOrWhitespace(errors, "password", "NotEmpty");
        if (java.util.Objects.toString(user.getPassword(), "").length() < 8 || java.util.Objects.toString(user.getPassword(), "").length() > 32) {
            errors.rejectValue("password", "Size.userForm.password");
        }

        if (!java.util.Objects.equals(user.getPasswordConfirm(), user.getPassword())) {
            errors.rejectValue("passwordConfirm", "Diff.userForm.passwordConfirm");
        }
    }
}
