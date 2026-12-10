package com.lakshya.backend.repository;

import com.lakshya.backend.model.HRQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface HRQuestionRepository extends JpaRepository<HRQuestion, Long> {

    @Query("SELECT h FROM HRQuestion h WHERE h.category = :category AND h.isActive = true")
    List<HRQuestion> findByCategory(@Param("category") String category);

    @Query("SELECT h FROM HRQuestion h WHERE h.isActive = true ORDER BY h.createdAt DESC")
    List<HRQuestion> findAllActiveOrderByCreatedDesc();
}
