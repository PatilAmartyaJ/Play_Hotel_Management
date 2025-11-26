package services

import models.{CheckIn, Room}
import repositories.{CheckInRepository, GuestRepository, HotelRepository}
import util.IDGenerator
import util.IDGenerator.IdType

import java.sql.Timestamp
import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

// Kafka
import org.apache.kafka.clients.producer.{KafkaProducer, ProducerRecord}

@Singleton
class CheckInService @Inject()(
                                checkInRepo: CheckInRepository,
                                guestRepo: GuestRepository,
                                hotelRepo: HotelRepository,
                                roomService: RoomService
                              )(implicit ec: ExecutionContext) {

  def checkIn(
               hotelId: String,
               roomNumber: String,
               guestId: String,
               numberOfGuests: Int,
               depositAmount: Option[BigDecimal] = None,
               expectedCheckInTime: Option[Timestamp] = None,
               idDocumentType: Option[String] = None,
               idDocumentNumber: Option[String] = None,
               remarks: Option[String] = None,
               handledByStaffId: Option[String] = None
             ): Future[CheckIn] = {

    val now = new Timestamp(System.currentTimeMillis())
    val checkInId = IDGenerator.generate(IdType.CheckIn)

    // Step 1: Verify hotel exists
    hotelRepo.findById(hotelId).flatMap {
      case Some(_) =>
        // Step 2: Verify guest exists
        guestRepo.findById(guestId).flatMap {
          case Some(_) =>
            // Step 3: Mark room as booked
            roomService.markAsBooked(hotelId, roomNumber, guestId).flatMap { room: Room =>

              // Step 4: Create CheckIn record
              val checkIn = CheckIn(
                checkInId = checkInId,
                bookingId = None,
                hotelId = hotelId,
                roomId = room.roomId,
                roomTypeId = room.roomTypeId,
                guestId = guestId,
                actualCheckInTime = now,
                expectedCheckInTime = expectedCheckInTime,
                numberOfGuests = numberOfGuests,
                depositAmount = depositAmount,
                idDocumentType = idDocumentType,
                idDocumentNumber = idDocumentNumber,
                remarks = remarks,
                handledByStaffId = handledByStaffId,
                status = "Confirmed",
                createdAt = now,
                updatedAt = now
              )
              checkInRepo.create(checkIn)
              // Step 5: Save to repository
//              checkInRepo.create(checkIn).map { savedCheckIn =>
//                // Step 6: Produce Kafka message
//                val topic = "hotel-booking-events"
//                val message =
//                  s"""{
//                     "checkInId": "${savedCheckIn.checkInId}",
//                     "hotelId": "$hotelId",
//                     "roomId": "${savedCheckIn.roomId}",
//                     "guestId": "$guestId",
//                     "timestamp": "$now"
//                   }"""
//                val record = new ProducerRecord[String, String](topic, savedCheckIn.checkInId, message)
//                kafkaProducer.send(record)
//
//                savedCheckIn
//              }
            }

          case None =>
            Future.failed(new IllegalArgumentException(s"Guest with ID $guestId does not exist"))
        }

      case None =>
        Future.failed(new IllegalArgumentException(s"Hotel with ID $hotelId does not exist"))
    }
  }


  def getAllCheckIns(limit: Int = 100, offset: Int = 0): Future[Seq[CheckIn]] = {
    checkInRepo.findAll(limit, offset)
  }

  def getCheckInsByHotel(hotelId: String, limit: Int = 100, offset: Int = 0): Future[Seq[CheckIn]] = {
    checkInRepo.findByHotelId(hotelId, limit, offset)
  }

  def getCheckInsByGuest(guestId: String): Future[Seq[CheckIn]] = {
    checkInRepo.findByGuestId(guestId)
  }

  def getActiveCheckIns(limit: Int = 100, offset: Int = 0): Future[Seq[CheckIn]] = {
    checkInRepo.findActiveCheckIns(limit, offset)
  }

  def getCheckInsByDateRange(startDate: Timestamp, endDate: Timestamp): Future[Seq[CheckIn]] = {
    checkInRepo.findByDateRange(startDate, endDate)
  }

  def getCheckInsByDateRangeQuery(startDate: Timestamp, endDate: Timestamp): Future[Seq[CheckIn]] = {
    getCheckInsByDateRange(startDate, endDate)
  }

  def getCheckInById(checkInId: String): Future[Option[CheckIn]] = {
    checkInRepo.findById(checkInId)
  }

  def getCheckInsByRoom(roomId: String, limit: Int = 100, offset: Int = 0): Future[Seq[CheckIn]] = {
    checkInRepo.findByRoomId(roomId, limit, offset)
  }

  def getCheckInsByStatus(status: String, limit: Int = 100, offset: Int = 0): Future[Seq[CheckIn]] = {
    checkInRepo.findByStatus(status, limit, offset)
  }

  // ADDITIONAL UTILITY METHODS

//  def getTodayCheckIns(): Future[Seq[CheckIn]] = {
//    val today = new Timestamp(System.currentTimeMillis())
//    val startOfDay = getStartOfDay(today)
//    val endOfDay = getEndOfDay(today)
//
//    checkInRepo.findByDateRange(startOfDay, endOfDay)
//  }
//
//  def getCheckInsForCurrentWeek(): Future[Seq[CheckIn]] = {
//    val now = System.currentTimeMillis()
//    val startOfWeek = getStartOfWeek(now)
//    val endOfWeek = getEndOfWeek(now)
//
//    checkInRepo.findByDateRange(new Timestamp(startOfWeek), new Timestamp(endOfWeek))
//  }
//
//  def updateCheckInStatus(checkInId: String, status: String): Future[Boolean] = {
//    checkInRepo.updateStatus(checkInId, status).map(_ > 0)
//  }
//
//  def getCheckInStatistics(hotelId: Option[String] = None): Future[Map[String, Int]] = {
//    for {
//      total <- hotelId match {
//        case Some(hId) => checkInRepo.countByHotel(hId)
//        case None => checkInRepo.countAll()
//      }
//      active <- hotelId match {
//        case Some(hId) => checkInRepo.countActiveByHotel(hId)
//        case None => checkInRepo.countActive()
//      }
//      completed <- hotelId match {
//        case Some(hId) => checkInRepo.countByStatusAndHotel("COMPLETED", hId)
//        case None => checkInRepo.countByStatus("COMPLETED")
//      }
//    } yield Map(
//      "total" -> total,
//      "active" -> active,
//      "completed" -> completed
//    )
//  }
//
//  // Find active check-in by room (useful for checkout process)
//  def findActiveCheckInByRoom(roomId: String): Future[Option[CheckIn]] = {
//    checkInRepo.findActiveByRoomId(roomId)
//  }
//
//  // Find active check-in by hotel, room and guest
//  def findActiveCheckInByHotelRoomGuest(hotelId: String, roomId: String, guestId: String): Future[Option[CheckIn]] = {
//    checkInRepo.findByHotelAndRoomAndGuest(hotelId, roomId, guestId)
//  }
//
//  // PRIVATE HELPER METHODS
//
//  private def getStartOfDay(timestamp: Timestamp): Timestamp = {
//    val localDateTime = timestamp.toLocalDateTime
//    val startOfDay = localDateTime.toLocalDate.atStartOfDay()
//    Timestamp.valueOf(startOfDay)
//  }
//
//  private def getEndOfDay(timestamp: Timestamp): Timestamp = {
//    val localDateTime = timestamp.toLocalDateTime
//    val endOfDay = localDateTime.toLocalDate.atTime(23, 59, 59)
//    Timestamp.valueOf(endOfDay)
//  }
//
//  private def getStartOfWeek(millis: Long): Long = {
//    val calendar = java.util.Calendar.getInstance()
//    calendar.setTimeInMillis(millis)
//    calendar.set(java.util.Calendar.DAY_OF_WEEK, calendar.getFirstDayOfWeek)
//    calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
//    calendar.set(java.util.Calendar.MINUTE, 0)
//    calendar.set(java.util.Calendar.SECOND, 0)
//    calendar.set(java.util.Calendar.MILLISECOND, 0)
//    calendar.getTimeInMillis
//  }
//
//  private def getEndOfWeek(millis: Long): Long = {
//    val startOfWeek = getStartOfWeek(millis)
//    startOfWeek + (7 * 24 * 60 * 60 * 1000) - 1
//  }
}
