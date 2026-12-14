package by.darkimpulsepoint.paymentservice.security;

import org.springframework.stereotype.Component;

@Component("access")
public class AccessChecker {

    public boolean isOwner(Long userId) {
        return userId != null && SecurityUtils.findCurrentUserId()
                .map(userId::equals)
                .orElse(false);
    }
}
