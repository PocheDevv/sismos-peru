package com.grupo6.sismos.repository;

import com.grupo6.sismos.entity.Usuario;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByUsernameAndEstado(String username, String estado);

    List<Usuario> findAllByOrderByNombreAsc();

    boolean existsByUsernameIgnoreCase(String username);

    long countByRolAndEstado(String rol, String estado);
}
