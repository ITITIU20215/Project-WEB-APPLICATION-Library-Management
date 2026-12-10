package com.library.fine.service;

import com.library.circulation.entity.Loan;
import com.library.circulation.gateway.FineGateway;
import com.library.fine.entity.Fine;
import com.library.fine.entity.FineStatus;
import com.library.fine.repository.FineRepository;
import com.library.setting.entity.Setting;
import com.library.setting.repository.SettingRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FineGatewayImpl implements FineGateway {

    private static final String BLOCK_THRESHOLD_KEY = "fine.block.threshold";
    private static final BigDecimal DEFAULT_BLOCK_THRESHOLD = new BigDecimal("50000");

    private final FineRepository fineRepository;
    private final FineCalculator fineCalculator;
    private final SettingRepository settingRepository;

    @Override
    @Transactional(readOnly = true)
    public boolean isMemberBlockedByFines(Long memberId) {
        return outstandingBalance(memberId).compareTo(blockThreshold()) >= 0;
    }

    @Override
    @Transactional
    public void onOverdueReturn(Loan loan, LocalDate returnDate) {
        int days = fineCalculator.daysOverdue(loan.getDueDate(), returnDate);
        if (days <= 0) {
            return;
        }
        if (fineRepository.findByLoanId(loan.getId()).isPresent()) {
            return;
        }
        Fine fine = new Fine();
        fine.setLoan(loan);
        fine.setMember(loan.getMember());
        fine.setDaysOverdue(days);
        fine.setAmount(fineCalculator.calculateAmount(days));
        fine.setStatus(FineStatus.UNPAID);
        fineRepository.save(fine);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal outstandingBalance(Long memberId) {
        BigDecimal balance = fineRepository.sumOutstandingByMemberId(memberId);
        return balance != null ? balance : BigDecimal.ZERO;
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal blockThreshold() {
        return settingRepository
                .findById(BLOCK_THRESHOLD_KEY)
                .map(Setting::getSettingValue)
                .map(
                        v -> {
                            try {
                                return new BigDecimal(v.trim());
                            } catch (NumberFormatException ex) {
                                return DEFAULT_BLOCK_THRESHOLD;
                            }
                        })
                .orElse(DEFAULT_BLOCK_THRESHOLD);
    }
}
