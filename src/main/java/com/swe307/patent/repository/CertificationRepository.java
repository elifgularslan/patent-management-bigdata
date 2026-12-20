package com.swe307.patent.repository;

import com.swe307.patent.dto.PatentCertificationDTO;
import com.swe307.patent.entity.Certification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CertificationRepository extends JpaRepository<Certification, Integer> {

    /**
     * DIMS #13: Authors - Patents Assignment (Join: Certifications)
     * 3 tabloyu (certifications, authors, patents) JOIN ederek tüm detayları getirir.
     */
    @Query("SELECT new com.swe307.patent.dto.PatentCertificationDTO(" +
           "c.id, a.id, a.name, a.address, p.id, p.title, p.description, c.issueDate, c.duration, c.imageName) " +
           "FROM Certification c " +
           "JOIN c.author a " +
           "JOIN c.patent p " +
           "ORDER BY c.id ASC")
    List<PatentCertificationDTO> findAllJoinedCertifications();
}
