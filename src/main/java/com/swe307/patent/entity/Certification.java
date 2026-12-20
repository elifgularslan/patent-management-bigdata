package com.swe307.patent.entity;

import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDate;

@Entity
@Table(name = "certifications")
public class Certification implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "author_id", nullable = false)
    private Author author;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "patent_id", nullable = false)
    private Patent patent;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "duration", nullable = false)
    private Integer duration;

    // HDFS üzerinde tutulan patent/sertifika görselinin dosya adı
    @Column(name = "image_name", length = 128)
    private String imageName;

    public Certification() {
    }

    public Certification(Author author, Patent patent, LocalDate issueDate, Integer duration, String imageName) {
        this.author = author;
        this.patent = patent;
        this.issueDate = issueDate;
        this.duration = duration;
        this.imageName = imageName;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Author getAuthor() {
        return author;
    }

    public void setAuthor(Author author) {
        this.author = author;
    }

    public Patent getPatent() {
        return patent;
    }

    public void setPatent(Patent patent) {
        this.patent = patent;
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
