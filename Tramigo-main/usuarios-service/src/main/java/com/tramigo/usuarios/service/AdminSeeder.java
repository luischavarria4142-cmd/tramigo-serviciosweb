package com.tramigo.usuarios.service;

import com.tramigo.usuarios.model.Usuario;
import com.tramigo.usuarios.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Garantiza que exista un usuario administrador inicial para los endpoints protegidos.
 */
@Component
public class AdminSeeder implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean enabled;
    private final String nombre;
    private final String apellido;
    private final String correo;
    private final String password;

    public AdminSeeder(UsuarioRepository usuarioRepository,
                       PasswordEncoder passwordEncoder,
                       @Value("${tramigo.admin.seed.enabled:true}") boolean enabled,
                       @Value("${tramigo.admin.seed.nombre:Administrador}") String nombre,
                       @Value("${tramigo.admin.seed.apellido:Tramigo}") String apellido,
                       @Value("${tramigo.admin.seed.correo:admin@tramigo.com}") String correo,
                       @Value("${tramigo.admin.seed.password:Admin123!}") String password) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.enabled = enabled;
        this.nombre = nombre;
        this.apellido = apellido;
        this.correo = correo;
        this.password = password;
    }

    @Override
    public void run(String... args) {
        if (!enabled || usuarioRepository.existsByCorreo(correo)) {
            return;
        }
        Usuario admin = new Usuario();
        admin.setNombre(nombre);
        admin.setApellido(apellido);
        admin.setTelefono("");
        admin.setCorreo(correo);
        admin.setContrasena(passwordEncoder.encode(password));
        admin.setRol("ADMIN");
        usuarioRepository.save(admin);
    }
}
