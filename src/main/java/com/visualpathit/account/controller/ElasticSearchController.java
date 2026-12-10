package com.visualpathit.account.controller;

import java.util.LinkedHashMap;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import com.visualpathit.account.service.UserService;
import com.visualpathit.account.utils.ElasticsearchUtil;
import tools.jackson.databind.json.JsonMapper;

@Controller
public class ElasticSearchController {
    private final UserService users;
    private final ElasticsearchUtil elastic;
    private final JsonMapper json = JsonMapper.builder().build();
    public ElasticSearchController(UserService users, ElasticsearchUtil elastic) {
        this.users = users; this.elastic = elastic;
    }
    @PostMapping("/user/elasticsearch")
    public String insert(Model model) throws Exception {
        for (var user : users.getList()) {
            var document = new LinkedHashMap<String, Object>();
            document.put("name", user.getUsername());
            document.put("DOB", user.getDateOfBirth());
            document.put("gender", user.getGender());
            elastic.request("PUT", "/users/_doc/" + user.getId(), json.writeValueAsString(document));
        }
        model.addAttribute("result", "Users indexed successfully");
        return "elasticeSearchRes";
    }
    @GetMapping("/rest/users/view/{id}")
    public String view(@PathVariable long id, Model model) throws Exception {
        model.addAttribute("result", json.readTree(elastic.request("GET", "/users/_doc/" + id, null)).path("_source").path("name").asString());
        return "elasticeSearchRes";
    }
    @PostMapping("/rest/users/update/{id}")
    public String update(@PathVariable long id, @RequestParam String gender, Model model) throws Exception {
        elastic.request("POST", "/users/_update/" + id, json.writeValueAsString(java.util.Map.of("doc", java.util.Map.of("gender", gender))));
        model.addAttribute("result", "Updated");
        return "elasticeSearchRes";
    }
    @PostMapping("/rest/users/delete/{id}")
    public String delete(@PathVariable long id, Model model) throws Exception {
        elastic.request("DELETE", "/users/_doc/" + id, null);
        model.addAttribute("result", "Deleted");
        return "elasticeSearchRes";
    }
}
