package co.posgomez.server.organization;

import co.posgomez.application.security.OrganizationService;
import co.posgomez.application.security.SecurityPorts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first owner when the cloud starts, only if no user exists and POS_OWNER_USERNAME and
 * POS_OWNER_PASSWORD are set. There is no public setup endpoint: nobody can "claim" the system from the internet.
 */
@Component
class InitialSetup implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InitialSetup.class);

    private final OrganizationService organization;
    private final SecurityPorts.UserRepository users;
    private final String username;
    private final String name;
    private final String password;

    InitialSetup(OrganizationService organization, SecurityPorts.UserRepository users,
                 @Value("${pos.setup.username:}") String username,
                 @Value("${pos.setup.name:}") String name,
                 @Value("${pos.setup.password:}") String password) {
        this.organization = organization;
        this.users = users;
        this.username = username;
        this.name = name;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.any()) {
            return;
        }
        if (username.isBlank() || password.isBlank()) {
            log.warn("No users yet. Set POS_OWNER_USERNAME and POS_OWNER_PASSWORD to create the owner.");
            return;
        }
        // Without POS_OWNER_NAME the owner is shown by their username (never a generic "Dueño").
        organization.setUpOwner(username, name.isBlank() ? username : name.strip(), password);
        log.info("Initial owner created: {}. Change the password and remove POS_OWNER_PASSWORD.", username);
    }
}
