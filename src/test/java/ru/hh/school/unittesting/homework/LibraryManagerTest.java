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
import static org.mockito.ArgumentMatchers.contains;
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

    private static final String BOOK_ID = "book-123";
    private static final String USER_ID = "user-456";
    private static final String ANOTHER_USER_ID = "user-789";

    @BeforeEach
    void beforeEach() {
        libraryManager = new LibraryManager(notificationService, userService);
    }

    @Test
    void addBook_ShouldAddNewBook() {
        libraryManager.addBook(BOOK_ID, 5);
        assertEquals(5, libraryManager.getAvailableCopies(BOOK_ID));
    }

    @Test
    void addBook_ShouldIncreaseQuantityForExistingBook() {
        libraryManager.addBook(BOOK_ID, 3);
        libraryManager.addBook(BOOK_ID, 2);
        assertEquals(5, libraryManager.getAvailableCopies(BOOK_ID));
    }

    @Test
    void borrowBook_ShouldSucceedWhenUserActiveAndBookAvailable() {
        libraryManager.addBook(BOOK_ID, 3);
        when(userService.isUserActive(USER_ID)).thenReturn(true);

        boolean result = libraryManager.borrowBook(BOOK_ID, USER_ID);

        assertTrue(result);
        assertEquals(2, libraryManager.getAvailableCopies(BOOK_ID));
        verify(notificationService).notifyUser(eq(USER_ID), contains("borrowed"));
    }

    @Test
    void borrowBook_ShouldFailWhenUserNotActive() {
        libraryManager.addBook(BOOK_ID, 3);
        when(userService.isUserActive(USER_ID)).thenReturn(false);

        boolean result = libraryManager.borrowBook(BOOK_ID, USER_ID);

        assertFalse(result);
        assertEquals(3, libraryManager.getAvailableCopies(BOOK_ID));
        verify(notificationService).notifyUser(eq(USER_ID), contains("not active"));
        verify(notificationService, never()).notifyUser(eq(USER_ID), contains("borrowed"));
    }

    @Test
    void borrowBook_ShouldFailWhenNoCopiesAvailable() {
        libraryManager.addBook(BOOK_ID, 0);
        when(userService.isUserActive(USER_ID)).thenReturn(true);

        boolean result = libraryManager.borrowBook(BOOK_ID, USER_ID);

        assertFalse(result);
        assertEquals(0, libraryManager.getAvailableCopies(BOOK_ID));
    }

    @Test
    void borrowBook_ShouldFailForNonExistentBook() {
        when(userService.isUserActive(USER_ID)).thenReturn(true);

        boolean result = libraryManager.borrowBook("non-existent", USER_ID);

        assertFalse(result);
        verify(notificationService, never()).notifyUser(anyString(), anyString());
    }

    @Test
    void returnBook_ShouldSucceedForBorrowedBook() {
        libraryManager.addBook(BOOK_ID, 3);
        when(userService.isUserActive(USER_ID)).thenReturn(true);
        libraryManager.borrowBook(BOOK_ID, USER_ID);

        boolean result = libraryManager.returnBook(BOOK_ID, USER_ID);

        assertTrue(result);
        assertEquals(3, libraryManager.getAvailableCopies(BOOK_ID));
        verify(notificationService).notifyUser(eq(USER_ID), contains("returned"));
    }

    @Test
    void returnBook_ShouldFailForNotBorrowedBook() {
        libraryManager.addBook(BOOK_ID, 3);

        boolean result = libraryManager.returnBook(BOOK_ID, USER_ID);

        assertFalse(result);
        assertEquals(3, libraryManager.getAvailableCopies(BOOK_ID));
        verify(notificationService, never()).notifyUser(eq(USER_ID), contains("returned"));
    }

    @Test
    void returnBook_ShouldFailWhenReturnedByDifferentUser() {
        libraryManager.addBook(BOOK_ID, 3);
        when(userService.isUserActive(USER_ID)).thenReturn(true);
        libraryManager.borrowBook(BOOK_ID, USER_ID);

        boolean result = libraryManager.returnBook(BOOK_ID, ANOTHER_USER_ID);

        assertFalse(result);
        assertEquals(2, libraryManager.getAvailableCopies(BOOK_ID));
        verify(notificationService, never()).notifyUser(anyString(), contains("returned"));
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
                Arguments.of(1, false, false, 0.5),
                Arguments.of(2, false, false, 1.0),
                Arguments.of(5, false, false, 2.5),

                Arguments.of(1, true, false, 0.75),
                Arguments.of(2, true, false, 1.5),
                Arguments.of(3, true, false, 2.25),
                Arguments.of(10, true, false, 7.5),

                Arguments.of(1, false, true, 0.4),
                Arguments.of(2, false, true, 0.8),
                Arguments.of(5, false, true, 2.0),
                Arguments.of(10, false, true, 4.0),

                Arguments.of(1, true, true, 0.6),
                Arguments.of(2, true, true, 1.2),
                Arguments.of(3, true, true, 1.8),
                Arguments.of(7, true, true, 4.2),
                Arguments.of(10, true, true, 6.0)
        );
    }

    @Test
    void calculateDynamicLateFee_ShouldThrowExceptionForNegativeDays() {
        assertThrows(IllegalArgumentException.class,
                () -> libraryManager.calculateDynamicLateFee(-1, false, false));
    }

    @Test
    void getAvailableCopies_ShouldReturnCorrectNumber() {
        assertEquals(0, libraryManager.getAvailableCopies(BOOK_ID));

        libraryManager.addBook(BOOK_ID, 5);
        assertEquals(5, libraryManager.getAvailableCopies(BOOK_ID));

        when(userService.isUserActive(USER_ID)).thenReturn(true);
        libraryManager.borrowBook(BOOK_ID, USER_ID);
        assertEquals(4, libraryManager.getAvailableCopies(BOOK_ID));
    }
}
