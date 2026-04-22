package com.intelligence.mcp.repository;

import com.intelligence.mcp.entity.ApiSpecDetails;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ApiSpecDetailsRepository extends JpaRepository<ApiSpecDetails, Integer> {
    List<ApiSpecDetails> findByApiIdOrderBySectionAscSeqAsc(String apiId);
}