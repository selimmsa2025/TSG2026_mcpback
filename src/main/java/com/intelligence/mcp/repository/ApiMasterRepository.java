package com.intelligence.mcp.repository;

import com.intelligence.mcp.entity.ApiMaster;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ApiMasterRepository extends JpaRepository<ApiMaster, String> {
}