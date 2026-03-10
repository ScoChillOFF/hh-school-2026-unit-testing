package ru.hh.school.unittesting.homework;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LibraryManagerTest {

    @Mock
    private NotificationService notificationService;

    @Mock
    private UserService userService;

    @InjectMocks
    private LibraryManager libraryManager;

    @BeforeEach
    void beforeEach() {
        libraryManager = new LibraryManager(notificationService, userService);
    }

    @Test
    void addBook_ShouldAddNewBook() {
        libraryManager.addBook("book-123", 5);
        assertEquals(5, libraryManager.getAvailableCopies("book-123"));
    }

    @Test
    void addBook_ShouldIncreaseQuantityForExistingBook() {
        libraryManager.addBook("book-123", 3);
        libraryManager.addBook("book-123", 2);
        assertEquals(5, libraryManager.getAvailableCopies("book-123"));
    }

    @Test
    void borrowBook_ShouldSucceedWhenUserActiveAndBookAvailable() {
        libraryManager.addBook("book-123", 3);
        when(userService.isUserActive("user-456")).thenReturn(true);

        boolean result = libraryManager.borrowBook("book-123", "user-456");

        assertTrue(result);
        assertEquals(2, libraryManager.getAvailableCopies("book-123"));
        verify(notificationService).notifyUser(eq("user-456"), eq("You have borrowed the book: book-123"));
    }

    @Test
    void borrowBook_ShouldFailWhenUserNotActive() {
        libraryManager.addBook("book-123", 3);
        when(userService.isUserActive("user-456")).thenReturn(false);

        boolean result = libraryManager.borrowBook("book-123", "user-456");

        assertFalse(result);
        assertEquals(3, libraryManager.getAvailableCopies("book-123"));
        verify(notificationService).notifyUser(eq("user-456"), eq("Your account is not active."));
        verify(notificationService, never()).notifyUser(eq("user-456"), eq("You have borrowed the book: book-123"));
    }

    @Test
    void borrowBook_ShouldFailWhenNoCopiesAvailable() {
        libraryManager.addBook("book-123", 0);
        when(userService.isUserActive("user-456")).thenReturn(true);

        boolean result = libraryManager.borrowBook("book-123", "user-456");

        assertFalse(result);
        assertEquals(0, libraryManager.getAvailableCopies("book-123"));
    }

    @Test
    void borrowBook_ShouldFailForNonExistentBook() {
        when(userService.isUserActive("user-456")).thenReturn(true);

        boolean result = libraryManager.borrowBook("non-existent", "user-456");

        assertFalse(result);
        verify(notificationService, never()).notifyUser(anyString(), anyString());
    }

    @Test
    void returnBook_ShouldSucceedForBorrowedBook() {
        libraryManager.addBook("book-123", 3);
        when(userService.isUserActive("user-456")).thenReturn(true);
        libraryManager.borrowBook("book-123", "user-456");

        boolean result = libraryManager.returnBook("book-123", "user-456");

        assertTrue(result);
        assertEquals(3, libraryManager.getAvailableCopies("book-123"));
        verify(notificationService).notifyUser(eq("user-456"), eq("You have returned the book: book-123"));
    }

    @Test
    void returnBook_ShouldFailForNotBorrowedBook() {
        libraryManager.addBook("book-123", 3);

        boolean result = libraryManager.returnBook("book-123", "user-456");

        assertFalse(result);
        assertEquals(3, libraryManager.getAvailableCopies("book-123"));
        verify(notificationService, never()).notifyUser(eq("user-456"), eq("You have returned the book: book-123"));
    }

    @Test
    void returnBook_ShouldFailWhenReturnedByDifferentUser() {
        libraryManager.addBook("book-123", 3);
        when(userService.isUserActive("user-456")).thenReturn(true);
        libraryManager.borrowBook("book-123", "user-456");

        boolean result = libraryManager.returnBook("book-123", "user-789");

        assertFalse(result);
        assertEquals(2, libraryManager.getAvailableCopies("book-123"));
        verify(notificationService, never()).notifyUser(eq("user-456"), eq("You have returned the book: book-123"));
    }

    @ParameterizedTest(name = "calculateDynamicLateFee - {0} days, bestseller={1}, premium={2} => {3}")
    @MethodSource("provideFeeCalculationScenarios")
    void calculateDynamicLateFee_ShouldCalculateCorrectFee(int overdueDays, boolean isBestseller,
                                                           boolean isPremiumMember, double expectedFee) {
        double fee = libraryManager.calculateDynamicLateFee(overdueDays, isBestseller, isPremiumMember);
        assertEquals(expectedFee, fee, 0.001);
    }

    private static Stream<Arguments> provideFeeCalculationScenarios() {
        return Stream.of(
                Arguments.of(0, false, false, 0.0),
                Arguments.of(5, false, false, 2.5),
                Arguments.of(1, true, false, 0.75),
                Arguments.of(1, false, true, 0.4),
                Arguments.of(1, true, true, 0.6)
        );
    }

    @Test
    void calculateDynamicLateFee_ShouldThrowExceptionForNegativeDays() {
        assertThrows(IllegalArgumentException.class,
                () -> libraryManager.calculateDynamicLateFee(-1, false, false));
    }
}