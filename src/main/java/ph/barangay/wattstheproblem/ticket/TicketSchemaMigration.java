package ph.barangay.wattstheproblem.ticket;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class TicketSchemaMigration implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public TicketSchemaMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        jdbcTemplate.update("UPDATE tickets SET priority = CASE WHEN urgent = TRUE THEN 'URGENT' ELSE 'NORMAL' END " +
                "WHERE exact_location = '' AND reported_by = ''");
        jdbcTemplate.update("UPDATE tickets SET urgent = (priority = 'URGENT')");
        jdbcTemplate.update("UPDATE tickets SET exact_location = purok " +
                "WHERE exact_location IS NULL OR TRIM(exact_location) = ''");
        jdbcTemplate.update("UPDATE tickets SET reported_by = (SELECT accounts.contact_name FROM accounts " +
                "WHERE accounts.id = tickets.owner_account_id) " +
                "WHERE reported_by IS NULL OR TRIM(reported_by) = ''");
    }
}