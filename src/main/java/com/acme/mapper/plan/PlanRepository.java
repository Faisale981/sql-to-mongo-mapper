package com.acme.mapper.plan;

import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

/** Spring Data repository for {@link StoredPlan}. */
public interface PlanRepository extends MongoRepository<StoredPlan, String> {

    /**
     * Lists the versions of the plans for a schema, newest first.
     *
     * @param schemaName the SQL schema name
     * @return stored plans ordered by descending version
     */
    List<StoredPlan> findBySchemaNameOrderByVersionDesc(String schemaName);
}
