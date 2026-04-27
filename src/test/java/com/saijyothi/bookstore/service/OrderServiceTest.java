package com.saijyothi.bookstore.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.saijyothi.bookstore.dto.CheckoutRequest;
import com.saijyothi.bookstore.dto.OrderResponse;
import com.saijyothi.bookstore.entity.AppUser;
import com.saijyothi.bookstore.entity.Book;
import com.saijyothi.bookstore.entity.CartItem;
import com.saijyothi.bookstore.entity.Order;
import com.saijyothi.bookstore.repository.BookRepository;
import com.saijyothi.bookstore.repository.CartItemRepository;
import com.saijyothi.bookstore.repository.OrderRepository;
import com.saijyothi.bookstore.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private BookRepository bookRepository;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, userRepository, cartItemRepository, bookRepository);
    }

    @Test
    void checkoutWithCashOnDeliveryFinalizesStockAndClearsMatchingCartItems() {
        AppUser user = buildUser(1L);
        Book book = buildBook(10L, BigDecimal.valueOf(200), 5);
        CartItem cartItem = buildCartItem(user, book, 2);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(cartItemRepository.findAllByUserIdOrderByIdAsc(1L)).thenReturn(List.of(cartItem));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(bookRepository.findAllById(List.of(10L))).thenReturn(List.of(book));

        OrderResponse response = orderService.checkout(
                1L,
                new CheckoutRequest(
                        "Nayan Dakhole",
                        "nayan@example.com",
                        "9876543210",
                        "123 Main Street",
                        "Nagpur",
                        "Maharashtra",
                        "440001",
                        "cod"));

        ArgumentCaptor<Order> savedOrders = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository, org.mockito.Mockito.times(2)).save(savedOrders.capture());
        verify(cartItemRepository).deleteAllByUserIdAndBookIdIn(eq(1L), eq(List.of(10L)));

        assertEquals(3, book.getStock());
        assertEquals(BigDecimal.valueOf(450), response.total());
        assertEquals("PENDING", savedOrders.getAllValues().get(1).getPaymentStatus().name());
        assertNotNull(response.orderId());
        assertTrue(response.orderId().startsWith("ORD"));
    }

    @Test
    void checkoutWithOnlinePaymentKeepsCartAndStockUntouchedUntilPaymentVerification() {
        AppUser user = buildUser(1L);
        Book book = buildBook(10L, BigDecimal.valueOf(600), 5);
        CartItem cartItem = buildCartItem(user, book, 1);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(cartItemRepository.findAllByUserIdOrderByIdAsc(1L)).thenReturn(List.of(cartItem));
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse response = orderService.checkout(
                1L,
                new CheckoutRequest(
                        "Nayan Dakhole",
                        "nayan@example.com",
                        "9876543210",
                        "123 Main Street",
                        "Nagpur",
                        "Maharashtra",
                        "440001",
                        "card"));

        verify(bookRepository, never()).findAllById(any());
        verify(cartItemRepository, never()).deleteAllByUserIdAndBookIdIn(any(), any());

        assertEquals(5, book.getStock());
        assertEquals(BigDecimal.valueOf(600), response.total());
        assertNotNull(response.orderId());
    }

    private AppUser buildUser(Long id) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setName("Nayan Dakhole");
        user.setEmail("nayan@example.com");
        return user;
    }

    private Book buildBook(Long id, BigDecimal price, int stock) {
        Book book = new Book();
        book.setId(id);
        book.setTitle("Distributed Systems");
        book.setAuthor("Sai Jyothi");
        book.setPrice(price);
        book.setCategory("Academic");
        book.setRating(BigDecimal.valueOf(4.5));
        book.setImage("/book.jpg");
        book.setDescription("Reference text");
        book.setIsbn("ISBN-" + id);
        book.setPages(200);
        book.setPublisher("Sai Jyothi");
        book.setLanguage("English");
        book.setStock(stock);
        return book;
    }

    private CartItem buildCartItem(AppUser user, Book book, int quantity) {
        CartItem cartItem = new CartItem();
        cartItem.setId(50L);
        cartItem.setUser(user);
        cartItem.setBook(book);
        cartItem.setQuantity(quantity);
        return cartItem;
    }
}
