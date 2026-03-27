package com.project2.controller;

import com.project2.model.*;
import com.project2.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/client")
public class ReportController {

    private final ReportService reportService;
    private final UserService userService;
    private final ProjectService projectService;

    public ReportController(ReportService reportService, UserService userService, ProjectService projectService) {
        this.reportService = reportService;
        this.userService = userService;
        this.projectService = projectService;
    }

    private User getCurrentUser(Authentication auth) {
        return userService.findByUsername(auth.getName()).orElseThrow();
    }

    @GetMapping("/report/{freelancerId}")
    public String reportForm(@PathVariable Long freelancerId, 
                            @RequestParam(required = false) Long projectId,
                            Authentication auth, Model model) {
        User client = getCurrentUser(auth);
        User freelancer = userService.findById(freelancerId).orElseThrow();
        
        model.addAttribute("user", client);
        model.addAttribute("freelancer", freelancer);
        
        if (projectId != null) {
            Project project = projectService.findById(projectId).orElseThrow();
            model.addAttribute("project", project);
        } else {
            // Find projects involving both client and freelancer
            List<Project> clientProjects = projectService.findByClient(client);
            model.addAttribute("projects", clientProjects.stream()
                .filter(p -> p.getAssignedFreelancer() != null && p.getAssignedFreelancer().getId().equals(freelancerId))
                .toList());
        }
        
        return "client/report-form";
    }

    @PostMapping("/report/submit")
    public String submitReport(@RequestParam Long freelancerId,
                               @RequestParam Long projectId,
                               @RequestParam String reason,
                               @RequestParam String description,
                               @RequestParam(required = false) String proofBase64,
                               Authentication auth,
                               RedirectAttributes redirectAttrs) {
        User client = getCurrentUser(auth);
        User freelancer = userService.findById(freelancerId).orElseThrow();
        Project project = projectService.findById(projectId).orElseThrow();

        reportService.submitReport(client, freelancer, project, reason, description, proofBase64);

        redirectAttrs.addFlashAttribute("success", "Report submitted successfully. Admin will review it shortly.");
        return "redirect:/client/reports";
    }

    @GetMapping("/reports")
    public String myReports(Authentication auth, Model model) {
        User client = getCurrentUser(auth);
        model.addAttribute("user", client);
        model.addAttribute("reports", reportService.getClientReports(client));
        return "client/reports";
    }
}
