package com.grupo6.sismos.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * HU-19, HU-36, HU-37 y HU-38: autenticación con login propio y autorización por rol.
 * <ul>
 *   <li>Sin sesión: solo /login y los recursos estáticos; el resto redirige al login.</li>
 *   <li>Todos los roles: ven listas, detalles y el dashboard.</li>
 *   <li>ANALISTA_SISMICO: registra y edita sismos, su seguimiento y las estaciones.</li>
 *   <li>EVALUADOR_DANOS: registra, edita y verifica reportes de afectación.</li>
 *   <li>ADMIN: todo lo anterior, más usuarios, catálogos e importación de CSV.</li>
 * </ul>
 * Lo que no está en esta lista se niega (denyAll).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String ADMIN = RolSistema.ADMIN.name();
    private static final String ANALISTA = RolSistema.ANALISTA_SISMICO.name();
    private static final String EVALUADOR = RolSistema.EVALUADOR_DANOS.name();
    private static final String[] TODOS = {ADMIN, ANALISTA, EVALUADOR, RolSistema.CONSULTA.name()};

    private static final String[] SOLO_ADMIN = {
            "/usuarios/**", "/importacion/**",
            "/ubigeos/nuevo", "/ubigeos/*/editar", "/ubigeos/*/eliminar",
            "/tipos-alerta/nuevo", "/tipos-dano/nuevo"
    };
    private static final String[] PANTALLAS_EVALUADOR = {"/sismos/*/reportes/nuevo", "/sismos/*/reportes/*/editar"};
    private static final String[] PANTALLAS_ANALISTA = {
            "/sismos/nuevo", "/sismos/*/editar", "/sismos/*/eliminar", "/sismos/*/seguimientos/nuevo",
            "/estaciones/nuevo", "/estaciones/*/editar"
    };
    private static final String[] CONSULTAS = {
            "/", "/dashboard", "/sismos/**", "/reportes/**", "/ubigeos/**",
            "/estaciones/**", "/tipos-alerta/**", "/tipos-dano/**", "/usgs/**"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   DaoAuthenticationProvider authenticationProvider) throws Exception {
        http
                .authenticationProvider(authenticationProvider)
                .authorizeHttpRequests(autorizacion -> autorizacion
                        .requestMatchers("/login", "/css/**", "/js/**", "/favicon.ico", "/error").permitAll()
                        // El aviso de acceso denegado (HU-37) lo ve cualquier usuario con sesión,
                        // también cuando llega reenviado desde un POST que se le negó.
                        .requestMatchers("/acceso-denegado").authenticated()
                        .requestMatchers(HttpMethod.POST, "/logout").authenticated()
                        .requestMatchers(SOLO_ADMIN).hasRole(ADMIN)
                        .requestMatchers(HttpMethod.POST, "/ubigeos/**", "/tipos-alerta/**", "/tipos-dano/**").hasRole(ADMIN)
                        .requestMatchers(PANTALLAS_EVALUADOR).hasAnyRole(ADMIN, EVALUADOR)
                        .requestMatchers(HttpMethod.POST, "/sismos/*/reportes", "/sismos/*/reportes/**").hasAnyRole(ADMIN, EVALUADOR)
                         .requestMatchers(PANTALLAS_ANALISTA).hasAnyRole(ADMIN, ANALISTA)
                        .requestMatchers("/importacion-sismos/**").hasAnyRole(ADMIN, ANALISTA)
                        .requestMatchers(HttpMethod.POST, "/sismos/**", "/estaciones/**").hasAnyRole(ADMIN, ANALISTA)
                        .requestMatchers(HttpMethod.GET, CONSULTAS).hasAnyRole(TODOS)
                        .anyRequest().denyAll())
                .formLogin(login -> login
                        .loginPage("/login")
                        .defaultSuccessUrl("/", true)
                        .failureUrl("/login?error")
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?salir")
                        .permitAll())
                .exceptionHandling(errores -> errores.accessDeniedPage("/acceso-denegado"));
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(UsuarioDetailsService usuarioDetailsService,
                                                            PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider proveedor = new DaoAuthenticationProvider(usuarioDetailsService);
        proveedor.setPasswordEncoder(passwordEncoder);
        return proveedor;
    }
}
