package com.project2.controller;

import com.project2.model.*;
import com.project2.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

@Controller
@RequestMapping("/admin/reports")
public class AdminReportController {

    private final ReportService reportService;
    private final DisputeService disputeService;
    private final AdminActionService adminActionService;
    private final UserService userService;
    private final NotificationService notificationService;

    public AdminReportController(ReportService reportService, DisputeService disputeService,
            AdminActionService adminActionService, UserService userService, NotificationService notificationService) {
        this.reportService = reportService;
        this.disputeService = disputeService;
        this.adminActionService = adminActionService;
        this.userService = userService;
        this.notificationService = notificationService;
    }

    private User getCurrentUser(Authentication auth) {
        return userService.findByUsername(auth.getName()).orElseThrow();
    }

    @GetMapping
    public String listReports(@RequestParam(required = false) String status, 
                             Authentication auth, Model model) {
        User admin = getCurrentUser(auth);
        List<Report> reports;
        if (status != null && !status.equalsIgnoreCase("ALL")) {
            reports = reportService.getReportsByStatus(status);
        } else {
            reports = reportService.getAllReports();
        }
        
        model.addAttribute("user", admin);
        model.addAttribute("reports", reports);
        model.addAttribute("currentStatus", status != null ? status : "ALL");
        model.addAttribute("unreadMessages", notificationService.countUnreadContactMessages());
        return "admin/reports/list";
    }

    @GetMapping("/{id}")
    public String reportDetail(@PathVariable Long id, Authentication auth, Model model) {
        User admin = getCurrentUser(auth);
        Report report = reportService.getReportById(id);
        
        model.addAttribute("user", admin);
        model.addAttribute("report", report);
        model.addAttribute("actions", adminActionService.getActionsForReport(report));
        model.addAttribute("unreadMessages", notificationService.countUnreadContactMessages());
        return "admin/reports/detail";
    }

    @PostMapping("/{id}/action")
    public String takeAction(@PathVariable Long id, 
                            @RequestParam String actionType,
                            @RequestParam(required = false) String notes,
                            Authentication auth,
                            RedirectAttributes redirectAttrs) {
        User admin = getCurrentUser(auth);
        Report report = reportService.getReportById(id);
        User freelancer = report.getFreelancer();

        switch (actionType) {
            case "WARN":
                notificationService.send(freelancer, "Official Warning", "You have received a warning: " + notes, "WARNING", "/freelancer/notifications");
                adminActionService.logAction(admin, report, "WARNED FREELANCER", notes);
                break;
            case "BLOCK":
                freelancer.setIsActive(false);
                userService.save(freelancer);
                notificationService.send(freelancer, "Account Blocked", "Your account has been blocked due to platform rule violations.", "BLOCK", null);
                adminActionService.logAction(admin, report, "BLOCKED FREELANCER", notes);
                break;
            case "DELETE":
                // In a real app, maybe soft delete. Here we just disable first.
                freelancer.setIsActive(false);
                userService.save(freelancer);
                adminActionService.logAction(admin, report, "DISABLED FREELANCER (FOR DELETION)", notes);
                break;
            case "RESOLVE":
                reportService.updateReportStatus(id, "RESOLVED");
                adminActionService.logAction(admin, report, "RESOLVED REPORT", notes);
                break;
        }

        redirectAttrs.addFlashAttribute("success", "Action " + actionType + " taken successfully.");
        return "redirect:/admin/reports/" + id;
    }

    @GetMapping("/{id}/dispute")
    public String disputeResolution(@PathVariable Long id, Authentication auth, Model model) {
        User admin = getCurrentUser(auth);
        Report report = reportService.getReportById(id);
        
        model.addAttribute("user", admin);
        model.addAttribute("report", report);
        model.addAttribute("unreadMessages", notificationService.countUnreadContactMessages());
        return "admin/reports/dispute";
    }

    @PostMapping("/{id}/dispute/resolve")
    public String resolveDispute(@PathVariable Long id,
                                @RequestParam String resolution,
                                @RequestParam BigDecimal amount,
                                Authentication auth,
                                RedirectAttributes redirectAttrs) {
        User admin = getCurrentUser(auth);
        Report report = reportService.getReportById(id);
        
        // Create dispute if doesn't exist or just resolve
        Dispute dispute = disputeService.createDispute(report.getProject(), report.getClient(), report.getFreelancer(), report, amount);
        disputeService.resolveDispute(dispute.getId(), resolution, admin);
        
        reportService.updateReportStatus(id, "RESOLVED");
        adminActionService.logAction(admin, report, "RESOLVED DISPUTE: " + resolution, "Amount: ₹" + amount);

        redirectAttrs.addFlashAttribute("success", "Dispute resolved: " + resolution);
        return "redirect:/admin/reports/" + id;
    }
}
