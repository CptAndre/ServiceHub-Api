package com.example.servicehub_api.security;

import com.example.servicehub_api.model.Usuario;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.List;
import java.util.Objects;

/** Identidade autenticada vinculada ao ID persistente, mesmo após trocar o e-mail. */
public final class AccountPrincipal extends User {
    private static final long serialVersionUID = 1L;
    private final Long accountId;

    public AccountPrincipal(Usuario user) {
        super(user.getEmail(), user.getPasswordHash(), user.isAtivo(), true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getPapel().name())));
        this.accountId = Objects.requireNonNull(user.getId(), "Usuário autenticado precisa de ID");
    }

    public Long getAccountId() {
        return accountId;
    }
}
