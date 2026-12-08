package com.showtime.booking;

import com.showtime.booking.BookingDtos.BookingDto;
import com.showtime.booking.BookingDtos.FoodLineDto;
import com.showtime.common.QrCodeService;
import com.showtime.notification.MailService;
import com.showtime.notification.SmsService;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.HtmlUtils;

/**
 * Sends the ticket (email with QR code, plus SMS) once a booking has committed.
 * Runs on a background thread, so a slow mail server never slows down or fails a payment.
 */
@Component
@RequiredArgsConstructor
public class TicketNotifier {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE, d MMM yyyy 'at' h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH);

    private final MailService mail;
    private final SmsService sms;
    private final QrCodeService qr;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onConfirmed(BookingConfirmedEvent event) {
        BookingDto b = event.booking();
        mail.send(emailFor(b, event.customerEmail()));
        sms.send(event.customerPhone(),
                "Showtime: booking " + b.reference() + " confirmed. " + b.show().movieTitle() + ", "
                        + b.show().theaterName() + ", " + b.show().startTime().format(SHORT) + ". Seats "
                        + String.join(", ", b.seats()) + ". Show this code at entry.");
    }

    private MailService.Message emailFor(BookingDto b, String to) {
        var show = b.show();
        String seats = String.join(", ", b.seats());
        String when = show.startTime().format(WHEN);

        StringBuilder text = new StringBuilder();
        text.append("Your tickets are confirmed.\n\n")
                .append(show.movieTitle()).append("\n")
                .append(show.theaterName()).append(", ").append(show.city()).append(" (").append(show.screenName()).append(")\n")
                .append(when).append("\n")
                .append("Seats: ").append(seats).append("\n")
                .append("Booking reference: ").append(b.reference()).append("\n");
        for (FoodLineDto f : b.food()) {
            text.append("Snack: ").append(f.quantity()).append(" x ").append(f.name()).append("\n");
        }
        text.append("Total paid: ").append(money(b.totalAmount())).append("\n");

        StringBuilder food = new StringBuilder();
        for (FoodLineDto f : b.food()) {
            food.append("<li>").append(f.quantity()).append(" x ").append(HtmlUtils.htmlEscape(f.name())).append("</li>");
        }
        String html = """
                <div style="font-family:Segoe UI,Arial,sans-serif;max-width:520px;margin:auto;color:#14183a">
                  <h2 style="margin:0 0 4px">Your tickets are confirmed</h2>
                  <p style="color:#6b7094;margin:0 0 16px">Show the code below at the entrance.</p>
                  <table style="width:100%%;border:1px solid #d8dbea;border-radius:12px;border-collapse:separate" cellpadding="14">
                    <tr>
                      <td>
                        <div style="font-size:20px;font-weight:700">%s</div>
                        <div>%s, %s</div>
                        <div>%s</div>
                        <div style="margin-top:8px"><b>%s</b></div>
                        <div style="color:#5561f0;font-weight:600">Seats %s</div>
                        %s
                        <div style="margin-top:8px">Total paid <b>%s</b></div>
                      </td>
                      <td style="text-align:center;border-left:2px dashed #d8dbea">
                        <img src="cid:qr" width="150" height="150" alt="QR code"/>
                        <div style="font-weight:700;letter-spacing:1px">%s</div>
                      </td>
                    </tr>
                  </table>
                </div>
                """.formatted(HtmlUtils.htmlEscape(show.movieTitle()), HtmlUtils.htmlEscape(show.theaterName()),
                HtmlUtils.htmlEscape(show.city()), HtmlUtils.htmlEscape(show.screenName()), when,
                HtmlUtils.htmlEscape(seats),
                food.length() == 0 ? "" : "<ul style=\"margin:8px 0;padding-left:18px\">" + food + "</ul>",
                money(b.totalAmount()), b.reference());

        return new MailService.Message(to, "Your tickets for " + show.movieTitle() + " (" + b.reference() + ")",
                text.toString(), html, Map.of("qr", qr.png(b.reference(), 300)));
    }

    private static String money(BigDecimal amount) {
        return "\u20B9" + amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }
}
