package com.brotherc.aquant.modelconfig.repository;

import com.brotherc.aquant.modelconfig.entity.AiModelProvider;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AiModelProviderRepository extends JpaRepository<AiModelProvider, Integer> {

    List<AiModelProvider> findByUserIdOrderByCreatedAtAsc(Long userId);

    List<AiModelProvider> findByUserIdAndProviderTypeOrderByCreatedAtAsc(Long userId, String providerType);

    Optional<AiModelProvider> findByIdAndUserId(Integer id, Long userId);

    boolean existsByUserIdAndName(Long userId, String name);

    boolean existsByUserIdAndNameAndIdNot(Long userId, String name, Integer id);

}
