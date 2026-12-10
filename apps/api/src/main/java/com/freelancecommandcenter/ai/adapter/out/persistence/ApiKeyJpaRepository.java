package com.freelancecommandcenter.ai.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ApiKeyJpaRepository extends JpaRepository<ApiKeyEntity, UUID> {}
