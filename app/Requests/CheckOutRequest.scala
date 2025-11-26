package Requests

import play.api.libs.json.{Format, JsString, Json, OWrites, Reads, Writes}

import java.sql.Timestamp
import java.time.{LocalDate, LocalDateTime, LocalTime}

case class CheckOutRequest(
                           hotelName: String,
                           roomNumber:String,
                           guestId: String,
                           actualCheckOutTime: Timestamp= Timestamp.valueOf(LocalDateTime.of(LocalDate.now(), LocalTime.of(11, 0))),
                           expectedCheckOutTime: Timestamp= Timestamp.valueOf(LocalDateTime.of(LocalDate.now(), LocalTime.of(11, 0))),
                           totalRoomCharges: BigDecimal,
                           additionalCharges: Option[BigDecimal] = None,
                           discounts: Option[BigDecimal] = None,
                           finalAmount: BigDecimal,
                           paymentStatus: String,
                           paymentMethod: Option[String] = None,
                           handledByStaffId: Option[String] = None,
                           remarks: Option[String] = None
                         )

object CheckOutRequest {


  implicit val timestampReads: Reads[Timestamp] =
    Reads[Timestamp](js =>
      js.validate[String].map(Timestamp.valueOf)
    )

  implicit val timestampWrites: Writes[Timestamp] =
    Writes[Timestamp](ts => JsString(ts.toString))

  implicit val timestampFormat: Format[Timestamp] =
    Format(timestampReads, timestampWrites)

  implicit val reads: Reads[CheckOutRequest] = Json.reads[CheckOutRequest]
  implicit val writes: OWrites[CheckOutRequest] = Json.writes[CheckOutRequest]
}

