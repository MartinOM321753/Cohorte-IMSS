package imss.gob.mx.cohorte.utils;

import imss.gob.mx.cohorte.modules.institucion.Institucion;
import imss.gob.mx.cohorte.modules.institucion.InstitucionRepository;
import imss.gob.mx.cohorte.modules.institucion.TipoInstitucion;
import imss.gob.mx.cohorte.modules.institucion.TipoInstitucionRepository;
import imss.gob.mx.cohorte.modules.persona.Persona;
import imss.gob.mx.cohorte.modules.persona.PersonaRepository;
import imss.gob.mx.cohorte.modules.permisos.UsuarioRol;
import imss.gob.mx.cohorte.modules.permisos.UsuarioRolRepository;
import imss.gob.mx.cohorte.modules.usuarios.role.Role;
import imss.gob.mx.cohorte.modules.usuarios.role.RoleRepository;
import imss.gob.mx.cohorte.modules.usuarios.user.BeanUser;
import imss.gob.mx.cohorte.modules.usuarios.user.UserRepository;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Configuration
@AllArgsConstructor
public class InitialConfig implements CommandLineRunner {

    private static final String ADMIN_DEFAULT_PASSWORD_ENV = "ADMIN_DEFAULT_PASSWORD";
    private static final String ADMIN_DEFAULT_PASSWORD_FALLBACK = "Ch4ng3M3!2026";
    private static final String BOT_USERNAME = "bot-whatsapp";

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PersonaRepository personaRepository;
    private final InstitucionRepository institucionRepository;
    private final TipoInstitucionRepository tipoInstitucionRepository;
    private final PasswordEncoder passwordEncoder;
    private final UsuarioRolRepository usuarioRolRepository;

    @Override
    @Transactional
    public void run(String... args) {
        Role rolRoot = ensureRole("ROOT");
        ensureRole("ADMINISTRADOR");
        ensureRole("RECEPCIONISTA");
        ensureRole("MEDICO");
        ensureRole("LABORATORISTA");
        ensureRole("ENCARGADO");

        Role rolBot = ensureRole("BOT");
        Institucion institucionRaiz = ensureInstitucionRaiz();

        ensureBotUser(rolBot, institucionRaiz);

        java.util.Optional<BeanUser> existing = userRepository.findByUsername("admin");
        if (existing.isPresent()) {
            ensureUserIsRoot(existing.get(), rolRoot);
            return;
        }

        Persona persona = personaRepository.findByEmail("garciawalit@gmail.com")
                .orElseGet(() -> {
                    Persona nuevaPersona = new Persona();
                    nuevaPersona.setNombre("Admin");
                    nuevaPersona.setApellidoPaterno("Cohorte");
                    nuevaPersona.setApellidoMaterno("Sistema");
                    nuevaPersona.setFechaNacimiento(LocalDate.of(1990, 1, 1));
                    nuevaPersona.setSexo(Persona.Sexo.M);
                    nuevaPersona.setTelefono("7772589476");
                    nuevaPersona.setEmail("garciawalit@gmail.com");
                    nuevaPersona.setFechaRegistro(LocalDateTime.now());
                    nuevaPersona.setFechaActualizacion(LocalDateTime.now());
                    return personaRepository.save(nuevaPersona);
                });

        BeanUser admin = new BeanUser();
        admin.setUsername("admin");
        String defaultPwd = System.getenv(ADMIN_DEFAULT_PASSWORD_ENV);
        if (defaultPwd == null || defaultPwd.isBlank()) {
            defaultPwd = ADMIN_DEFAULT_PASSWORD_FALLBACK;
        }
        admin.setPassword(passwordEncoder.encode(defaultPwd));
        admin.setActivo(true);
        admin.setRol(rolRoot);
        admin.setInstitucion(institucionRaiz);
        admin.setPersona(persona);
        admin.setFechaCreacion(LocalDateTime.now());
        admin.setFechaActualizacion(LocalDateTime.now());

        BeanUser saved = userRepository.save(admin);

        UsuarioRol ur = new UsuarioRol();
        ur.setUsuario(saved);
        ur.setRol(rolRoot);
        ur.setFechaAsignacion(LocalDateTime.now());
        usuarioRolRepository.save(ur);
    }

    @SuppressWarnings("deprecation")
    private void ensureUserIsRoot(BeanUser user, Role rolRoot) {
        boolean changed = false;

        if (user.getRol() == null || !"ROOT".equals(user.getRol().getRole())) {
            user.setRol(rolRoot);
            changed = true;
        }

        if (changed) {
            userRepository.save(user);
        }

        if (!usuarioRolRepository.existsByUsuarioAndRol(user, rolRoot)) {
            usuarioRolRepository.deleteAllByUsuario(user);
            usuarioRolRepository.flush();
            UsuarioRol ur = new UsuarioRol();
            ur.setUsuario(user);
            ur.setRol(rolRoot);
            ur.setFechaAsignacion(LocalDateTime.now());
            usuarioRolRepository.save(ur);
        }
    }

    private void ensureBotUser(Role rolBot, Institucion institucion) {
        if (userRepository.findByUsername(BOT_USERNAME).isPresent()) {
            return;
        }

        String randomPassword = UUID.randomUUID().toString();

        Persona persona = new Persona();
        persona.setNombre("Bot");
        persona.setApellidoPaterno("WhatsApp");
        persona.setApellidoMaterno("Sistema");
        persona.setFechaNacimiento(LocalDate.of(2000, 1, 1));
        persona.setSexo(Persona.Sexo.M);
        persona.setTelefono("0000000000");
        persona.setEmail("bot@cohorte.local");
        persona.setFechaRegistro(LocalDateTime.now());
        persona.setFechaActualizacion(LocalDateTime.now());
        persona = personaRepository.save(persona);

        BeanUser bot = new BeanUser();
        bot.setUsername(BOT_USERNAME);
        bot.setPassword(passwordEncoder.encode(randomPassword));
        bot.setActivo(true);
        bot.setRol(rolBot);
        bot.setInstitucion(institucion);
        bot.setPersona(persona);
        bot.setFechaCreacion(LocalDateTime.now());
        bot.setFechaActualizacion(LocalDateTime.now());
        BeanUser saved = userRepository.save(bot);

        UsuarioRol ur = new UsuarioRol();
        ur.setUsuario(saved);
        ur.setRol(rolBot);
        ur.setFechaAsignacion(LocalDateTime.now());
        usuarioRolRepository.save(ur);

        log.info("╔══════════════════════════════════════════════════════════════════╗");
        log.info("║  Usuario bot-whatsapp creado con contrasena temporal:            ║");
        log.info("║  {}  ║", randomPassword);
        log.info("║  Cambiela desde el panel ROOT y actualice BOT_PASSWORD en .env   ║");
        log.info("╚══════════════════════════════════════════════════════════════════╝");
    }

    private Role ensureRole(String roleName) {
        return roleRepository.findByRole(roleName)
                .orElseGet(() -> {
                    Role role = new Role();
                    role.setRole(roleName);
                    return roleRepository.saveAndFlush(role);
                });
    }

    /**
     * Garantiza la existencia de una institución raíz (sin institución padre) —
     * es la única autorizada para otorgar permisos de módulo a otras
     * instituciones y sirve de "home" del usuario administrador inicial.
     */
    private Institucion ensureInstitucionRaiz() {
        TipoInstitucion tipoImss = tipoInstitucionRepository.findByNombreIgnoreCase("IMSS")
                .orElseGet(() -> {
                    TipoInstitucion tipo = new TipoInstitucion();
                    tipo.setNombre("IMSS");
                    tipo.setActivo(true);
                    return tipoInstitucionRepository.saveAndFlush(tipo);
                });
        @SuppressWarnings("unused")
        TipoInstitucion tipoInsp = tipoInstitucionRepository.findByNombreIgnoreCase("INSP").orElseGet(() -> {
            TipoInstitucion tipo = new TipoInstitucion();
            tipo.setNombre("INSP");
            tipo.setActivo(true);
            return tipoInstitucionRepository.saveAndFlush(tipo);
        });

        return institucionRepository.findByNombreIgnoreCase("IMSS Cuernavaca - Sede Central")
                .orElseGet(() -> {
                    Institucion raiz = new Institucion();
                    raiz.setUuid(UUID.randomUUID().toString());
                    raiz.setNombre("IMSS Cuernavaca - Sede Central");
                    raiz.setTipoInstitucion(tipoImss);
                    raiz.setInstitucionPadre(null);
                    raiz.setEstado("Morelos");
                    raiz.setCiudad("Cuernavaca");
                    raiz.setTieneBiobanco(true);
                    raiz.setActivo(true);
                    raiz.setFechaRegistro(Timestamp.from(Instant.now()));
                    return institucionRepository.saveAndFlush(raiz);
                });
    }
}
