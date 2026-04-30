package tech.ada.tenthirty.ecommerce.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tech.ada.tenthirty.ecommerce.exception.NotFoundException;
import tech.ada.tenthirty.ecommerce.model.Compra;
import tech.ada.tenthirty.ecommerce.model.Item;
import tech.ada.tenthirty.ecommerce.model.StatusCompra;
import tech.ada.tenthirty.ecommerce.payload.CompraRequest;
import tech.ada.tenthirty.ecommerce.payload.response.CompraResponse;
import tech.ada.tenthirty.ecommerce.queue.ReservarItemEstoqueProducer;
import tech.ada.tenthirty.ecommerce.repository.CompraRepository;
import tech.ada.tenthirty.ecommerce.repository.ItemRepository;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RealizarCompraServiceTest {

    private ItemRepository itemRepository;
    private NotificarClienteService notificarClienteService;
    private ReservarItemEstoqueProducer reservarItemEstoqueProducer;
    private CompraRepository compraRepository;
    private ModificarStatusCompraService modificarStatusCompraService;

    private RealizarCompraService service;

    @BeforeEach
    void setup() {
        itemRepository = mock(ItemRepository.class);
        notificarClienteService = mock(NotificarClienteService.class);
        reservarItemEstoqueProducer = mock(ReservarItemEstoqueProducer.class);
        compraRepository = mock(CompraRepository.class);
        modificarStatusCompraService = mock(ModificarStatusCompraService.class);

        service = new RealizarCompraService(
                itemRepository,
                notificarClienteService,
                reservarItemEstoqueProducer,
                compraRepository,
                modificarStatusCompraService
        );
    }

    @Test
    void deveLancarErroQuandoCompraNaoExiste() {
        CompraRequest request = new CompraRequest();
        request.setCompraId("123");

        when(compraRepository.findByIdentificador("123"))
                .thenReturn(Optional.empty());

        assertThrows(NotFoundException.class,
                () -> service.realizarCompra(request));
    }

    @Test
    void deveRealizarCompraComSucesso() {
        Compra compra = new Compra();
        compra.setIdentificador("123");

        CompraRequest request = new CompraRequest();
        request.setCompraId("123");

        when(compraRepository.findByIdentificador("123"))
                .thenReturn(Optional.of(compra));

        when(itemRepository.findByCompraId(any()))
                .thenReturn(java.util.List.of());

        CompraResponse response = service.realizarCompra(request);

        // Verificações adicionais
        assertNotNull(response);
        assertEquals("123", response.getId());
        assertTrue(response.getItens().isEmpty()); // simulamos lista vazia

        verify(modificarStatusCompraService).execute(compra, StatusCompra.PENDENTE);
        verify(notificarClienteService).enviarConfirmacaoCompraCliente("123");
        verify(reservarItemEstoqueProducer).publish(any());
    }

    @Test
    void deveMapearItensDaCompra() {
        Compra compra = new Compra();
        compra.setIdentificador("456");
        compra.setId(2L);

        Item item = new Item();
        item.setSku("SKU123");
        item.setQuantidadeUnidade(3);
        item.setValorUnitario(BigDecimal.valueOf(100.0));

        when(compraRepository.findByIdentificador("456")).thenReturn(Optional.of(compra));
        when(itemRepository.findByCompraId(compra.getId())).thenReturn(java.util.List.of(item));

        CompraRequest request = new CompraRequest();
        request.setCompraId("456");

        CompraResponse response = service.realizarCompra(request);

        assertEquals("456", response.getId());
        assertEquals(1, response.getItens().size());
        assertEquals("SKU123", response.getItens().get(0).getSkuId());
        assertEquals(3, response.getItens().get(0).getQuantidade());
        assertEquals(100.0, response.getItens().get(0).getValorUnitario());
    }




}
