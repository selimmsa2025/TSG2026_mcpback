package com.intelligence.mcp.repository;

import com.intelligence.mcp.entity.Mcp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface McpRepository extends JpaRepository<Mcp, Long> {
    Optional<Mcp> findByName(String name);
    boolean existsByName(String name);
    List<Mcp> findByNameContaining(String name);
}