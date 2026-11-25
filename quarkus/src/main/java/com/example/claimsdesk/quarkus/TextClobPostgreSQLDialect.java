package com.example.claimsdesk.quarkus;

import java.sql.Types;
import org.hibernate.boot.model.TypeContributions;
import org.hibernate.dialect.PostgreSQLDialect;
import org.hibernate.engine.jdbc.dialect.spi.DialectResolutionInfo;
import org.hibernate.service.ServiceRegistry;
import org.hibernate.type.descriptor.jdbc.ClobJdbcType;

/**
 * Temporary, until the integration drops {@code @Lob} from the shared entities ({@code Claim.description},
 * {@code ClaimNote.body}): the changelog makes those columns {@code text} on PostgreSQL, which Hibernate would read as
 * a large object. This reads and writes them as strings.
 */
public class TextClobPostgreSQLDialect extends PostgreSQLDialect {

    public TextClobPostgreSQLDialect() {
        super();
    }

    public TextClobPostgreSQLDialect(DialectResolutionInfo info) {
        super(info);
    }

    @Override
    protected void contributePostgreSQLTypes(TypeContributions contributions, ServiceRegistry registry) {
        super.contributePostgreSQLTypes(contributions, registry);
        contributions.getTypeConfiguration().getJdbcTypeRegistry().addDescriptor(Types.CLOB, ClobJdbcType.STRING_BINDING);
    }
}
