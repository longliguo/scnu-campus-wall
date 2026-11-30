package edu.scnu.campuswall.trigger.http.admin;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import java.util.Collection;
import java.util.List;

/** 会话只保留身份，不在内存会话中保留密码摘要。 */
public class AdminPrincipal implements UserDetails {
    private static final long serialVersionUID = 1L;
    private final String id;
    private final String username;
    private transient String password;
    public AdminPrincipal(String id, String username, String password) {
        this.id = id;
        this.username = username;
        this.password = password;
    }
    public String id() { return id; }
    @Override public String getUsername() { return username; }
    @Override public String getPassword() { return password; }
    @Override public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"));
    }
    public void erasePassword() { password = null; }
}
