package com.visualpathit.account.controller;

import com.visualpathit.account.model.User;
import com.visualpathit.account.service.SecurityService;
import com.visualpathit.account.service.UserService;
import com.visualpathit.account.utils.MemcachedUtils;
import com.visualpathit.account.validator.UserValidator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;

@Controller
public class UserController {

    @Autowired
    private UserService userService;

    @Autowired
    private SecurityService securityService;

    @Autowired
    private UserValidator userValidator;

    @InitBinder
    public void bind(org.springframework.web.bind.WebDataBinder binder) {
        binder.setAllowedFields("username", "userEmail", "password", "passwordConfirm", "dateOfBirth",
            "fatherName", "motherName", "gender", "language", "maritalStatus", "nationality",
            "permanentAddress", "tempAddress", "phoneNumber", "secondaryPhoneNumber",
            "primaryOccupation", "secondaryOccupation", "skills", "workingExperience");
    }

    @GetMapping("/registration")
    public String registration(Model model) {
        model.addAttribute("userForm", new User());
        return "registration";
    }

    @PostMapping("/registration")
    public String registration(@ModelAttribute("userForm") @Valid User userForm, BindingResult bindingResult, Model model) {
        if (!bindingResult.hasErrors()) userValidator.validate(userForm, bindingResult);

        if (bindingResult.hasErrors()) {
            return "registration";
        }

        userService.save(userForm);
        boolean loginSuccessful = securityService.autologin(userForm.getUsername(), userForm.getPasswordConfirm());
        if (!loginSuccessful) {
            return "redirect:/login?error";
        }

        return "redirect:/welcome";
    }

    @GetMapping({"/", "/login"})
    public String login(Model model, @RequestParam(value = "error", required = false) String error,
                        @RequestParam(value = "logout", required = false) String logout) {
        if (error != null) {
            model.addAttribute("error", "Your username and password is invalid.");
        }
        if (logout != null) {
            model.addAttribute("message", "You have been logged out successfully.");
        }
        return "login";
    }

    @GetMapping("/welcome")
    public String welcome(Model model) {
        return "welcome";
    }

    @GetMapping("/index")
    public String indexHome(Model model) {
        return "index_home";
    }

    @GetMapping("/users")
    public String getAllUsers(Model model) {
        List<User> users = userService.getList();
        model.addAttribute("users", users);
        return "userList";
    }

    @GetMapping("/users/{id}")
    public String getOneUser(@PathVariable("id") String id, Model model) {
        User user = MemcachedUtils.memcachedGetData(id);
        String result = "Data is From Cache";
        if (user == null) {
            user = userService.findById(Long.parseLong(id));
            if (user == null) throw new com.visualpathit.account.UserNotFoundException("User not found");
            result = MemcachedUtils.memcachedSetData(user, id);
        }
        model.addAttribute("user", user);
        model.addAttribute("Result", result);
        return "user";
    }

    @GetMapping("/user/{username}")
    public String userUpdate(@PathVariable("username") String username, Model model, java.security.Principal principal) {
        if (!username.equals(principal.getName())) throw new org.springframework.security.access.AccessDeniedException("Access denied");
        User user = userService.findByUsername(username);
        model.addAttribute("user", user);
        return "userUpdate";
    }

    @PostMapping("/user/{username}")
    public String userUpdateProfile(@PathVariable("username") String username, @ModelAttribute("user") User userForm, java.security.Principal principal) {
        if (!username.equals(principal.getName())) throw new org.springframework.security.access.AccessDeniedException("Access denied");
        User user = userService.findByUsername(username);
        updateUserDetails(user, userForm);
        userService.update(user);
        MemcachedUtils.invalidate(String.valueOf(user.getId()));
        return "welcome";
    }

    private void updateUserDetails(User user, User userForm) {
        // Login names are immutable.
        user.setUserEmail(userForm.getUserEmail());
        user.setDateOfBirth(userForm.getDateOfBirth());
        user.setFatherName(userForm.getFatherName());
        user.setMotherName(userForm.getMotherName());
        user.setGender(userForm.getGender());
        user.setLanguage(userForm.getLanguage());
        user.setMaritalStatus(userForm.getMaritalStatus());
        user.setNationality(userForm.getNationality());
        user.setPermanentAddress(userForm.getPermanentAddress());
        user.setTempAddress(userForm.getTempAddress());
        user.setPhoneNumber(userForm.getPhoneNumber());
        user.setSecondaryPhoneNumber(userForm.getSecondaryPhoneNumber());
        user.setPrimaryOccupation(userForm.getPrimaryOccupation());
        user.setSecondaryOccupation(userForm.getSecondaryOccupation());
        user.setSkills(userForm.getSkills());
        user.setWorkingExperience(userForm.getWorkingExperience());
    }

}
