package ru.edupath.service;

import org.springframework.stereotype.Service;
import ru.edupath.entity.AdminPermission;
import ru.edupath.entity.User;
import ru.edupath.entity.UserRole;

import java.util.EnumSet;
import java.util.Set;

@Service
public class AdminPermissionService {

    public Set<AdminPermission> defaultPermissions(UserRole role) {
        if (role == UserRole.ADMIN) {
            return EnumSet.allOf(AdminPermission.class);
        }
        return EnumSet.noneOf(AdminPermission.class);
    }

    public Set<AdminPermission> effectivePermissions(User user) {
        if (user.getRole() == UserRole.ADMIN) {
            return EnumSet.allOf(AdminPermission.class);
        }
        Set<AdminPermission> result = EnumSet.noneOf(AdminPermission.class);
        result.addAll(user.getAdminPermissions());
        return result;
    }

    public void applyPermissions(User user, Set<AdminPermission> requested) {
        if (user.getRole() == UserRole.ADMIN) {
            user.setAdminPermissions(EnumSet.allOf(AdminPermission.class));
            return;
        }
        user.setAdminPermissions(
                requested == null || requested.isEmpty()
                        ? EnumSet.noneOf(AdminPermission.class)
                        : EnumSet.copyOf(requested)
        );
    }
}
