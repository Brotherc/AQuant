package com.brotherc.aquant.modelconfig.repository;

import com.brotherc.aquant.modelconfig.entity.AiModelConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AiModelConfigRepository extends JpaRepository<AiModelConfig, Integer> {

    List<AiModelConfig> findByUserIdOrderByCreatedAtAsc(Long userId);

    List<AiModelConfig> findByUserIdAndProviderIdOrderByCreatedAtAsc(Long userId, Integer providerId);

    Optional<AiModelConfig> findByIdAndUserId(Integer id, Long userId);

    boolean existsByUserIdAndProviderIdAndModelName(Long userId, Integer providerId, String modelName);

    boolean existsByUserIdAndProviderIdAndModelNameAndIdNot(
            Long userId,
            Integer providerId,
            String modelName,
            Integer id
    );

    void deleteByProviderIdAndUserId(Integer providerId, Long userId);

    @Query("SELECT m.providerId, COUNT(m.id) FROM AiModelConfig m WHERE m.userId = :userId GROUP BY m.providerId")
    List<Object[]> countModelsGroupByProviderId(@Param("userId") Long userId);

}
