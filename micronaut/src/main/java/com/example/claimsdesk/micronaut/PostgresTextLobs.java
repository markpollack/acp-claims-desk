package com.example.claimsdesk.micronaut;

import org.hibernate.boot.model.TypeContributions;
import org.hibernate.dialect.DatabaseVersion;
import org.hibernate.dialect.PostgreSQLDialect;
import org.hibernate.service.ServiceRegistry;
import org.hibernate.type.SqlTypes;
import org.hibernate.type.descriptor.jdbc.LongVarcharJdbcType;

/**
 * Temporary, until the core's {@code @Lob} strings ({@code Claim.description}, {@code ClaimNote.body}) lose the
 * {@code @Lob}: PostgreSQL with those columns read and written as the {@code text} the changelog makes, not as large
 * objects, which Hibernate 6 reads by {@code oid} and fails on.
 */
public class PostgresTextLobs extends PostgreSQLDialect {

    public PostgresTextLobs() {
        super(DatabaseVersion.make(18));
    }

    @Override
    public void contributeTypes(TypeContributions contributions, ServiceRegistry serviceRegistry) {
        super.contributeTypes(contributions, serviceRegistry);
        contributions.getTypeConfiguration().getJdbcTypeRegistry().addDescriptor(SqlTypes.CLOB, LongVarcharJdbcType.INSTANCE);
    }
}
