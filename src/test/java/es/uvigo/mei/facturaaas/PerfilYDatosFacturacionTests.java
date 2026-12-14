package es.uvigo.mei.facturaaas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import es.uvigo.mei.facturaaas.model.FormaPago;
import es.uvigo.mei.facturaaas.model.Usuario;
import es.uvigo.mei.facturaaas.repository.DatosFacturacionRepository;
import es.uvigo.mei.facturaaas.repository.FormaPagoRepository;
import es.uvigo.mei.facturaaas.repository.TipoIVARepository;
import es.uvigo.mei.facturaaas.repository.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PerfilYDatosFacturacionTests {
    @Autowired private MockMvc mvc;
    @Autowired private UsuarioRepository usuarios;
    @Autowired private DatosFacturacionRepository datosFacturacion;
    @Autowired private FormaPagoRepository formasPago;
    @Autowired private TipoIVARepository tiposIVA;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private EntityManager entityManager;

    @Test
    void cambioDePasswordFuncionaConJwtYNuevoLogin() throws Exception {
        String respuesta = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"login\":\"user\",\"password\":\"user123\"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(respuesta, "$.token");
        mvc.perform(put("/api/perfil").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"nombre":"Usuario Demo","email":"user@facturaaas.com",
                     "password":"nueva123","repetirPassword":"nueva123"}
                    """))
            .andExpect(status().isOk());
        entityManager.flush();
        entityManager.clear();
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"login\":\"user\",\"password\":\"nueva123\"}"))
            .andExpect(status().isOk());
    }

    @Test
    void perfilPermiteEditarSoloDatosPropiosYCambiarPassword() throws Exception {
        Usuario original = usuarios.findByLogin("user").orElseThrow();
        String fechaCreacion = original.getFechaCreacion().toString();
        mvc.perform(get("/api/perfil").with(user("user").roles("USUARIO")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.login").value("user"))
            .andExpect(jsonPath("$.password").doesNotExist());

        mvc.perform(put("/api/perfil").with(user("user").roles("USUARIO"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"nombre":"Nuevo nombre","email":"nuevo@example.com",
                     "password":"secreto","repetirPassword":"secreto",
                     "login":"admin","rol":"ADMINISTRADOR","activo":false}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.login").value("user"))
            .andExpect(jsonPath("$.rol").value("USUARIO"))
            .andExpect(jsonPath("$.activo").value(true))
            .andExpect(jsonPath("$.password").doesNotExist());

        Usuario actualizado = usuarios.findByLogin("user").orElseThrow();
        assertEquals("Nuevo nombre", actualizado.getNombre());
        assertEquals("nuevo@example.com", actualizado.getEmail());
        assertEquals(fechaCreacion, actualizado.getFechaCreacion().toString());
        assertTrue(passwordEncoder.matches("secreto", actualizado.getPassword()));

        mvc.perform(put("/api/perfil").with(user("user").roles("USUARIO"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\":\"Otro\",\"email\":\"nuevo@example.com\"}"))
            .andExpect(status().isOk());
        assertTrue(passwordEncoder.matches("secreto", actualizado.getPassword()));
    }

    @Test
    void perfilRechazaPasswordsInvalidosYEmailDuplicadoSinGuardar() throws Exception {
        Usuario original = usuarios.findByLogin("user").orElseThrow();
        String password = original.getPassword();
        String nombre = original.getNombre();
        String[] cuerpos = {
            "{\"nombre\":\"Cambio\",\"email\":\"nuevo@example.com\",\"password\":\"secreto\",\"repetirPassword\":\"distinto\"}",
            "{\"nombre\":\"Cambio\",\"email\":\"nuevo@example.com\",\"password\":\"123\",\"repetirPassword\":\"123\"}",
            "{\"nombre\":\"Cambio\",\"email\":\"nuevo@example.com\",\"repetirPassword\":\"secreto\"}",
            "{\"nombre\":\"Cambio\",\"email\":\"admin@facturaaas.com\"}",
            "{\"nombre\":\"Cambio\",\"email\":\"invalido\"}"
        };
        for (String cuerpo : cuerpos) {
            mvc.perform(put("/api/perfil").with(user("user").roles("USUARIO"))
                    .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isBadRequest());
        }
        assertEquals(nombre, original.getNombre());
        assertEquals(password, original.getPassword());
    }

    @Test
    void facturacionCreaActualizaYLeeDatosDelUsuario() throws Exception {
        Usuario usuario = usuarios.findByLogin("user").orElseThrow();
        Long ivaId = tiposIVA.findAll().get(0).getId();
        Long formaId = formasPago.findByUsuarioId(usuario.getId()).get(0).getId();
        mvc.perform(get("/api/datos-facturacion").with(user("user").roles("USUARIO")))
            .andExpect(status().isNotFound());

        String cuerpo = """
            {"nombreComercial":"Comercio","nif":"12345678Z","domicilio":"Calle 1",
             "localidad":"Vigo","codigoPostal":"36201","provincia":"Pontevedra",
             "telefono":"123456789","emailContacto":"contacto@example.com",
             "cuentaBancaria":"ES123","tipo":"AUTONOMO",
             "tipoIVADefectoId":%d,"formaPagoDefectoId":%d}
            """.formatted(ivaId, formaId);
        mvc.perform(put("/api/datos-facturacion").with(user("user").roles("USUARIO"))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.usuarioId").value(usuario.getId()))
            .andExpect(jsonPath("$.tipoIVADefectoId").value(ivaId))
            .andExpect(jsonPath("$.formaPagoDefectoId").value(formaId));
        entityManager.flush();
        entityManager.clear();
        mvc.perform(get("/api/datos-facturacion").with(user("user").roles("USUARIO")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nombreComercial").value("Comercio"))
            .andExpect(jsonPath("$.tipo").value("AUTONOMO"))
            .andExpect(jsonPath("$.cuentaBancaria").value("ES123"));

        mvc.perform(put("/api/datos-facturacion").with(user("user").roles("USUARIO"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"nombreComercial\":\"Actualizado\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nombreComercial").value("Actualizado"))
            .andExpect(jsonPath("$.tipoIVADefectoId").doesNotExist());
        assertEquals(1, datosFacturacion.count());
    }

    @Test
    void facturacionRechazaReferenciasAjenasYDatosInvalidos() throws Exception {
        Usuario otro = Usuario.builder().login("otro").password("hash").nombre("Otro")
            .email("otro@example.com").rol(Usuario.Rol.USUARIO).build();
        usuarios.saveAndFlush(otro);
        FormaPago formaAjena = FormaPago.builder().usuario(otro).descripcion("Ajena")
            .numeroPagos(1).periodicidadDias(0).build();
        formasPago.saveAndFlush(formaAjena);
        String[] cuerpos = {
            "{\"usuarioId\":" + otro.getId() + "}",
            "{\"formaPagoDefectoId\":" + formaAjena.getId() + "}",
            "{\"tipoIVADefectoId\":999999}",
            "{\"emailContacto\":\"invalido\"}",
            "{\"tipo\":\"INVALIDO\"}"
        };
        for (String cuerpo : cuerpos) {
            mvc.perform(put("/api/datos-facturacion").with(user("user").roles("USUARIO"))
                    .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isBadRequest());
        }
        assertEquals(0, datosFacturacion.count());
    }

    @Test
    void facturacionNoPermiteLeerNiSobrescribirElRegistroDeOtroUsuario() throws Exception {
        Usuario otro = Usuario.builder().login("otro").password("hash").nombre("Otro")
            .email("otro@example.com").rol(Usuario.Rol.USUARIO).build();
        usuarios.saveAndFlush(otro);
        mvc.perform(put("/api/datos-facturacion").with(user("user").roles("USUARIO"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"nombreComercial\":\"Propio\"}"))
            .andExpect(status().isOk());
        Long id = datosFacturacion.findByUsuarioId(usuarios.findByLogin("user").orElseThrow().getId())
            .orElseThrow().getId();
        mvc.perform(get("/api/datos-facturacion").with(user("otro").roles("USUARIO")))
            .andExpect(status().isNotFound());
        mvc.perform(put("/api/datos-facturacion").with(user("otro").roles("USUARIO"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\":" + id + ",\"nombreComercial\":\"Ajeno\"}"))
            .andExpect(status().isBadRequest());
        mvc.perform(get("/api/datos-facturacion").with(user("user").roles("USUARIO")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.nombreComercial").value("Propio"));
    }

    @Test
    void endpointsExigenUsuarioAutenticadoConRolUsuario() throws Exception {
        for (String ruta : new String[]{"/api/perfil", "/api/datos-facturacion"}) {
            mvc.perform(get(ruta)).andExpect(status().is4xxClientError());
            mvc.perform(get(ruta).with(user("admin").roles("ADMINISTRADOR")))
                .andExpect(status().isForbidden());
        }
    }
}
