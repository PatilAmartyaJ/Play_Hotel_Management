package repositories

import models.CheckOut

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}
import play.api.db.slick.DatabaseConfigProvider
import slick.jdbc.JdbcProfile
import tables.CheckOuts

import java.sql.Timestamp
import java.time.LocalDateTime

@Singleton
class CheckOutRepository @Inject()(dbConfigProvider: DatabaseConfigProvider)(implicit ec: ExecutionContext) {

  val dbConfig = dbConfigProvider.get[JdbcProfile]
  import dbConfig._
  import profile.api._

  private val checkOuts = TableQuery[CheckOuts]

  def create(checkOut: CheckOut): Future[CheckOut] = {
    val insert = checkOuts += checkOut
    db.run(insert).map(_ => checkOut) // return the same CheckOut
  }


  def findById(id: String): Future[Option[CheckOut]] =
    db.run(checkOuts.filter(_.checkOutId === id).result.headOption)




  // 2. Create CheckOut
  def createCheckOut(checkOut: CheckOut): Future[Either[String, CheckOut]] = {
    // Validate before creating
    validateCheckOut(checkOut).flatMap {
      case Right(validatedCheckOut) =>
        db.run(checkOuts += validatedCheckOut)
          .map(_ => Right(validatedCheckOut))
          .recover {
            case ex: Exception =>
              Left(s"Failed to create checkout: ${ex.getMessage}")
          }
      case Left(error) =>
        Future.successful(Left(error))
    }
  }

  // 3. Find by Booking ID
  def findByBookingId(bookingId: String): Future[Option[CheckOut]] = {
    db.run(checkOuts.filter(_.bookingId === bookingId).result.headOption)
  }

  // 4. Find by Guest ID
  def findByGuestId(guestId: String): Future[Seq[CheckOut]] = {
    db.run(checkOuts.filter(_.guestId === guestId).result)
  }

  // 5. Find by Room ID
  def findByRoomId(roomId: String): Future[Seq[CheckOut]] = {
    db.run(checkOuts.filter(_.roomId === roomId).result)
  }

  // 6. Find by Date Range
  def findByDateRange(startDate: Timestamp, endDate: Timestamp): Future[Seq[CheckOut]] = {
    db.run(checkOuts.filter(co => co.actualCheckOutTime >= startDate && co.actualCheckOutTime <= endDate).result)
  }

  // 7. Find Today's CheckOuts
  def findTodaysCheckOuts(): Future[Seq[CheckOut]] = {
    val today = Timestamp.valueOf(LocalDateTime.now().toLocalDate.atStartOfDay())
    val tomorrow = Timestamp.valueOf(LocalDateTime.now().plusDays(1).toLocalDate.atStartOfDay())
    findByDateRange(today, tomorrow)
  }

  // 8. Update Payment Status
  def updatePaymentStatus(checkOutId: String, paymentStatus: String, paymentMethod: Option[String]): Future[Either[String, CheckOut]] = {
    findById(checkOutId).flatMap {
      case Some(existingCheckOut) =>
        val updatedCheckOut = existingCheckOut.copy(
          paymentStatus = paymentStatus,
          paymentMethod = paymentMethod,
          updatedAt = Timestamp.valueOf(LocalDateTime.now())
        )
        db.run(checkOuts.filter(_.checkOutId === checkOutId).update(updatedCheckOut))
          .map(_ => Right(updatedCheckOut))
          .recover {
            case ex: Exception => Left(s"Failed to update payment status: ${ex.getMessage}")
          }
      case None =>
        Future.successful(Left(s"CheckOut with ID $checkOutId not found"))
    }
  }

  // 9. Calculate Revenue by Date Range
  def calculateRevenue(startDate: Timestamp, endDate: Timestamp): Future[BigDecimal] = {
    db.run(
      checkOuts
        .filter(co => co.actualCheckOutTime >= startDate && co.actualCheckOutTime <= endDate)
        .map(_.finalAmount)
        .sum
        .result
    ).map(_.getOrElse(BigDecimal(0)))
  }


  // 11. Delete CheckOut (for admin purposes)
  def deleteCheckOut(checkOutId: String): Future[Either[String, Boolean]] = {
    findById(checkOutId).flatMap {
      case Some(_) =>
        db.run(checkOuts.filter(_.checkOutId === checkOutId).delete)
          .map(_ => Right(true))
          .recover {
            case ex: Exception => Left(s"Failed to delete checkout: ${ex.getMessage}")
          }
      case None =>
        Future.successful(Left(s"CheckOut with ID $checkOutId not found"))
    }
  }

  // Validation method
  private def validateCheckOut(checkOut: CheckOut): Future[Either[String, CheckOut]] = {
    // Add validation logic here
    val validations = List(
      if (checkOut.finalAmount < 0) Some("Final amount cannot be negative") else None,
      if (checkOut.actualCheckOutTime == null) Some("Actual checkout time is required") else None,
      if (!List("paid", "pending", "partially_paid").contains(checkOut.paymentStatus))
        Some("Invalid payment status") else None
    ).flatten

    if (validations.isEmpty) {
      Future.successful(Right(checkOut))
    } else {
      Future.successful(Left(validations.mkString(", ")))
    }
  }

}
