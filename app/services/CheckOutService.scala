package services

import models.{CheckIn, CheckOut,  Room}
import repositories.{CheckInRepository, CheckOutRepository, GuestRepository, HotelRepository, RoomRepository}

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}
import java.sql.Timestamp
import java.util.UUID

@Singleton
class CheckOutService @Inject()(
                                 checkoutRepo: CheckOutRepository,
                                 checkInRepo: CheckInRepository,
                                 hotelRepo: HotelRepository,
                                 roomRepo: RoomRepository,
                                 guestRepo: GuestRepository,
                                 roomService: RoomService
                               )(implicit ec: ExecutionContext) {

  def checkOut(
                hotelName: String,
                roomNumber: String,
                guestId: String,
                actualCheckOutTime: Timestamp,
                expectedCheckOutTime: Timestamp,
                totalRoomCharges: BigDecimal,
                additionalCharges: Option[BigDecimal] = None,
                discounts: Option[BigDecimal] = None,
                finalAmount: BigDecimal,
                paymentStatus: String,
                paymentMethod: Option[String] = None,
                handledByStaffId: Option[String] = None,
                remarks: Option[String] = None
              ): Future[CheckOut] = {

    val now = new Timestamp(System.currentTimeMillis())

    // Step 1: Verify hotel exists by name
    hotelRepo.findByNameCaseInsensitive(hotelName).flatMap {
      case Some(hotel) =>
        // Step 2: Verify guest exists
        guestRepo.findById(guestId).flatMap {
          case Some(_) =>
            // Step 3: Find room by hotel ID and room number
            roomRepo.findByHotelAndRoomNumber(hotel.hotelId, roomNumber).flatMap {
              case Some(room) =>
                // Step 4: Find active check-in for this room and guest
                checkInRepo.findByHotelAndRoomAndGuest(hotel.hotelId, room.roomId, guestId).flatMap {
                  case Some(checkIn) =>
                    // Step 5: Mark room as available
                    roomService.markAsUnBooked(hotel.hotelId, roomNumber).flatMap { updatedRoom: Room =>

                      // Step 6: Create Checkout record
                      val checkout = CheckOut.create(
                        checkInId = checkIn.checkInId,
                        bookingId = checkIn.bookingId,
                        roomId = room.roomId,
                        guestId = guestId,
                        actualCheckOutTime = actualCheckOutTime,
                        expectedCheckOutTime = expectedCheckOutTime,
                        totalRoomCharges = totalRoomCharges,
                        additionalCharges = additionalCharges,
                        discounts = discounts,
                        finalAmount = finalAmount,
                        paymentStatus = paymentStatus,
                        paymentMethod = paymentMethod,
                        handledByStaffId = handledByStaffId,
                        remarks = remarks
                      )

                      // Step 7: Save checkout to repository
                      checkoutRepo.create(checkout)
                      //                      .map { savedCheckout =>
//                        // Step 8: Update check-in status to "CHECKED_OUT"
//                        checkInRepo.updateStatus(checkIn.checkInId, "CHECKED_OUT")
//
//                        // Step 9: Produce Kafka message (if needed)
//                        // val topic = "hotel-checkout-events"
//                        // val message =
//                        //   s"""{
//                        //      "checkOutId": "${savedCheckout.checkOutId}",
//                        //      "checkInId": "${checkIn.checkInId}",
//                        //      "hotelId": "${hotel.hotelId}",
//                        //      "roomId": "${room.roomId}",
//                        //      "guestId": "$guestId",
//                        //      "finalAmount": $finalAmount,
//                        //      "timestamp": "$now"
//                        //    }"""
//                        // val record = new ProducerRecord[String, String](topic, savedCheckout.checkOutId, message)
//                        // kafkaProducer.send(record)
//
//                        savedCheckout
//                      }
                    }

                  case None =>
                    Future.failed(new IllegalArgumentException(s"No active check-in found for guest $guestId in room $roomNumber at hotel $hotelName"))
                }

              case None =>
                Future.failed(new IllegalArgumentException(s"Room $roomNumber not found in hotel $hotelName"))
            }

          case None =>
            Future.failed(new IllegalArgumentException(s"Guest with ID $guestId does not exist"))
        }

      case None =>
        Future.failed(new IllegalArgumentException(s"Hotel with name '$hotelName' does not exist"))
    }
  }

  // Additional helper method to mark room as available

}