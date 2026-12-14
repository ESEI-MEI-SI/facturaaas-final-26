package es.uvigo.mei.facturaaas.service;

import es.uvigo.mei.facturaaas.dto.DatosFacturacionDTO;
import es.uvigo.mei.facturaaas.model.DatosFacturacion;
import es.uvigo.mei.facturaaas.model.FormaPago;
import es.uvigo.mei.facturaaas.model.TipoIVA;
import es.uvigo.mei.facturaaas.model.Usuario;
import es.uvigo.mei.facturaaas.repository.DatosFacturacionRepository;
import es.uvigo.mei.facturaaas.repository.FormaPagoRepository;
import es.uvigo.mei.facturaaas.repository.TipoIVARepository;
import es.uvigo.mei.facturaaas.repository.UsuarioRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class DatosFacturacionService {
    private final DatosFacturacionRepository datosFacturacionRepository;
    private final UsuarioRepository usuarioRepository;
    private final TipoIVARepository tipoIVARepository;
    private final FormaPagoRepository formaPagoRepository;

    @Transactional(readOnly = true)
    public Optional<DatosFacturacionDTO> obtener(String login) {
        Usuario usuario = obtenerUsuario(login);
        return datosFacturacionRepository.findByUsuarioId(usuario.getId()).map(this::convertirADTO);
    }

    public DatosFacturacionDTO guardar(String login, DatosFacturacionDTO dto) {
        Usuario usuario = obtenerUsuario(login);
        DatosFacturacion datos = datosFacturacionRepository.findByUsuarioId(usuario.getId())
            .orElseGet(DatosFacturacion::new);
        if ((dto.getUsuarioId() != null && !dto.getUsuarioId().equals(usuario.getId()))
                || (dto.getId() != null && !dto.getId().equals(datos.getId()))) {
            throw new RuntimeException("Los datos de facturación no pertenecen al usuario");
        }

        TipoIVA tipoIVA = null;
        if (dto.getTipoIVADefectoId() != null) {
            tipoIVA = tipoIVARepository.findById(dto.getTipoIVADefectoId())
                .orElseThrow(() -> new RuntimeException("Tipo de IVA no encontrado"));
        }
        FormaPago formaPago = null;
        if (dto.getFormaPagoDefectoId() != null) {
            formaPago = formaPagoRepository.findById(dto.getFormaPagoDefectoId())
                .filter(forma -> forma.getUsuario().getId().equals(usuario.getId()))
                .orElseThrow(() -> new RuntimeException("Forma de pago no encontrada para el usuario"));
        }

        datos.setUsuario(usuario);
        datos.setNombreComercial(dto.getNombreComercial());
        datos.setNif(dto.getNif());
        datos.setDomicilio(dto.getDomicilio());
        datos.setLocalidad(dto.getLocalidad());
        datos.setCodigoPostal(dto.getCodigoPostal());
        datos.setProvincia(dto.getProvincia());
        datos.setTelefono(dto.getTelefono());
        datos.setEmailContacto(dto.getEmailContacto());
        datos.setCuentaBancaria(dto.getCuentaBancaria());
        datos.setTipo(dto.getTipo());
        datos.setTipoIVADefecto(tipoIVA);
        datos.setFormaPagoDefecto(formaPago);
        return convertirADTO(datosFacturacionRepository.save(datos));
    }

    private Usuario obtenerUsuario(String login) {
        return usuarioRepository.findByLogin(login)
            .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));
    }

    private DatosFacturacionDTO convertirADTO(DatosFacturacion datos) {
        DatosFacturacionDTO dto = new DatosFacturacionDTO();
        dto.setId(datos.getId());
        dto.setUsuarioId(datos.getUsuario().getId());
        dto.setNombreComercial(datos.getNombreComercial());
        dto.setNif(datos.getNif());
        dto.setDomicilio(datos.getDomicilio());
        dto.setLocalidad(datos.getLocalidad());
        dto.setCodigoPostal(datos.getCodigoPostal());
        dto.setProvincia(datos.getProvincia());
        dto.setTelefono(datos.getTelefono());
        dto.setEmailContacto(datos.getEmailContacto());
        dto.setCuentaBancaria(datos.getCuentaBancaria());
        dto.setTipo(datos.getTipo());
        dto.setTipoIVADefectoId(datos.getTipoIVADefecto() != null ? datos.getTipoIVADefecto().getId() : null);
        dto.setFormaPagoDefectoId(datos.getFormaPagoDefecto() != null ? datos.getFormaPagoDefecto().getId() : null);
        return dto;
    }
}
