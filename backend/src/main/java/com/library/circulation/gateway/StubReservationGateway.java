package com.library.circulation.gateway;

import com.library.inventory.entity.BookCopy;
import com.library.inventory.entity.CopyStatus;

public class StubReservationGateway implements ReservationGateway {

    @Override
    public boolean isCopyHeldForMember(Long copyId, Long memberId) {
        return false;
    }

    @Override
    public boolean hasPendingReservationsForBook(Long bookId) {
        return false;
    }

    @Override
    public CopyStatus assignReturnedCopy(BookCopy copy) {
        return CopyStatus.AVAILABLE;
    }
}
