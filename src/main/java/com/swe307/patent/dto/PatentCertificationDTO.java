package com.swe307.patent.dto;

import java.io.Serializable;
import java.time.LocalDate;

public class PatentCertificationDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer certificationId;
    private Integer authorId;
    private String authorName;
    private String authorAddress;
    private Integer patentId;
    private String patentTitle;
    private String patentDescription;
    private LocalDate issueDate;
    private Integer duration;
    private String imageName;

    public PatentCertificationDTO() {
    }

    public PatentCertificationDTO(
            Integer certificationId,
            Integer authorId,
            String authorName,
            String authorAddress,
            Integer patentId,
            String patentTitle,
            String patentDescription,
            LocalDate issueDate,
            Integer duration,
            String imageName) {
        this.certificationId = certificationId;
        this.authorId = authorId;
        this.authorName = authorName;
        this.authorAddress = authorAddress;
        this.patentId = patentId;
        this.patentTitle = patentTitle;
        this.patentDescription = patentDescription;
        this.issueDate = issueDate;
        this.duration = duration;
        this.imageName = imageName;
    }

    public Integer getCertificationId() {
        return certificationId;
    }

    public void setCertificationId(Integer certificationId) {
        this.certificationId = certificationId;
    }

    public Integer getAuthorId() {
        return authorId;
    }

    public void setAuthorId(Integer authorId) {
        this.authorId = authorId;
    }

    public String getAuthorName() {
        return authorName;
    }

    public void setAuthorName(String authorName) {
        this.authorName = authorName;
    }

    public String getAuthorAddress() {
        return authorAddress;
    }

    public void setAuthorAddress(String authorAddress) {
        this.authorAddress = authorAddress;
    }

    public Integer getPatentId() {
        return patentId;
    }

    public void setPatentId(Integer patentId) {
        this.patentId = patentId;
    }

    public String getPatentTitle() {
        return patentTitle;
    }

    public void setPatentTitle(String patentTitle) {
        this.patentTitle = patentTitle;
    }

    public String getPatentDescription() {
        return patentDescription;
    }

    public void setPatentDescription(String patentDescription) {
        this.patentDescription = patentDescription;
    }

    public LocalDate getIssueDate() {
        return issueDate;
    }

    public void setIssueDate(LocalDate issueDate) {
        this.issueDate = issueDate;
    }

    public Integer getDuration() {
        return duration;
    }

    public void setDuration(Integer duration) {
        this.duration = duration;
    }

    public String getImageName() {
        return imageName;
    }

    public void setImageName(String imageName) {
        this.imageName = imageName;
    }
}
