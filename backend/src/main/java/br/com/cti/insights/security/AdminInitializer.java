package br.com.cti.insights.security;

import br.com.cti.insights.model.Consultor;
import br.com.cti.insights.model.Perfil;
import br.com.cti.insights.repository.ConsultorRepository;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminInitializer implements ApplicationRunner {
    private final ConsultorRepository consultores;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String senhaInicial;

    public AdminInitializer(ConsultorRepository consultores, PasswordEncoder passwordEncoder,
            @Value("${app.admin.email}") String email,
            @Value("${app.admin.initial-password}") String senhaInicial) {
        this.consultores = consultores;
        this.passwordEncoder = passwordEncoder;
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.senhaInicial = senhaInicial;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (senhaInicial.isBlank()) throw new IllegalStateException("A senha inicial do admin é obrigatória.");

        Consultor admin = consultores.findByEmailIgnoreCase(email).orElseGet(() -> {
            Consultor novo = new Consultor();
            novo.setNome("Administrador");
            novo.setEmail(email);
            return novo;
        });

        // Uma conta já promovida mantém sua senha nas próximas inicializações.
        if (admin.getId() != null && admin.getPerfil() == Perfil.ADMIN) return;

        admin.setPerfil(Perfil.ADMIN);
        admin.setSenha(passwordEncoder.encode(senhaInicial));
        consultores.save(admin);
    }
}
