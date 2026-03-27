package com.project2.service;

import com.project2.model.*;
import com.project2.repository.ReportRepository;
import com.project2.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class ReportService {

    private final ReportRepository reportRepository;
    private final NotificationService notificationService;
    private final UserRepository userRepository;

    public ReportService(ReportRepository reportRepository, NotificationService notificationService,
            UserRepository userRepository) {
        this.reportRepository = reportRepository;
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    @Transactional
    public Report submitReport(User client, User freelancer, Project project, String reason, String description, String proofFile) {
        Report report = new Report();
        report.setClient(client);
        report.setFreelancer(freelancer);
        report.setProject(project);
        report.setReason(reason);
        report.setDescription(description);
        report.setProofFile(proofFile);
        report.setStatus("PENDING");

        Report savedReport = reportRepository.save(report);

        // Notify Admins
        List<User> admins = userRepository.findByRole(Role.ADMIN);
        for (User admin : admins) {
            notificationService.send(admin, 
                "🔔 New Report Submitted", 
                "Client: " + client.getFullName() + " reported Freelancer: " + freelancer.getFullName() + " for " + reason, 
                "REPORT", 
                "/admin/reports/" + savedReport.getId());
        }

        return savedReport;
    }

    public List<Report> getAllReports() {
        return reportRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<Report> getReportsByStatus(String status) {
        return reportRepository.findByStatusOrderByCreatedAtDesc(status);
    }

    public Report getReportById(Long id) {
        return reportRepository.findById(id).orElseThrow(() -> new RuntimeException("Report not found"));
    }

    @Transactional
    public void updateReportStatus(Long reportId, String status) {
        Report report = getReportById(reportId);
        report.setStatus(status);
        reportRepository.save(report);
    }

    public List<Report> getClientReports(User client) {
        return reportRepository.findByClientOrderByCreatedAtDesc(client);
    }
}
