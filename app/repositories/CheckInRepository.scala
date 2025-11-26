
package repositories

import models.{CheckIn, Room}

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}
import play.api.db.slick.DatabaseConfigProvider
import slick.jdbc.JdbcProfile
import tables.CheckIns

import java.sql.Timestamp

@Singleton
class CheckInRepository @Inject()(dbConfigProvider: DatabaseConfigProvider)(implicit ec: ExecutionContext) {

  val dbConfig = dbConfigProvider.get[JdbcProfile]
  import dbConfig._
  import profile.api._

  private val checkIns = TableQuery[CheckIns]

  def create(checkIn: CheckIn): Future[CheckIn] = {
    val insert = checkIns += checkIn
    db.run(insert).map(_ => checkIn)  // Return the same room, since ID is already generated
  }

  def findByHotelAndRoomAndGuest(hotelId: String, roomId: String, guestId: String): Future[Option[CheckIn]] = {
    db.run(
      checkIns
        .filter(_.hotelId === hotelId)
        .filter(_.roomId === roomId)
        .filter(_.guestId === guestId)
        .filter(_.status === "CONFIRMED") // Only active check-ins
        .result
        .headOption
    )
  }
  def updateStatus(checkInId: String, status: String): Future[Int] = {
    val currentTimestamp = new Timestamp(System.currentTimeMillis())

    db.run(
      checkIns
        .filter(_.checkInId === checkInId)
        .map(checkIn => (checkIn.status, checkIn.updatedAt))
        .update((status, currentTimestamp))
    )
  }


  def findById(checkInId: String): Future[Option[CheckIn]] = {
    db.run(checkIns.filter(_.checkInId === checkInId).result.headOption)
  }

  def findAll(limit: Int = 100, offset: Int = 0): Future[Seq[CheckIn]] = {
    db.run(
      checkIns
        .sortBy(_.createdAt.desc)
        .drop(offset)
        .take(limit)
        .result
    )
  }

  def findByHotelId(hotelId: String, limit: Int = 100, offset: Int = 0): Future[Seq[CheckIn]] = {
    db.run(
      checkIns
        .filter(_.hotelId === hotelId)
        .sortBy(_.createdAt.desc)
        .drop(offset)
        .take(limit)
        .result
    )
  }

  def findByGuestId(guestId: String): Future[Seq[CheckIn]] = {
    db.run(
      checkIns
        .filter(_.guestId === guestId)
        .sortBy(_.createdAt.desc)
        .result
    )
  }

  def findActiveCheckIns(limit: Int = 100, offset: Int = 0): Future[Seq[CheckIn]] = {
    db.run(
      checkIns
        .filter(_.status === "ACTIVE")
        .sortBy(_.createdAt.desc)
        .drop(offset)
        .take(limit)
        .result
    )
  }

  def findByDateRange(startDate: Timestamp, endDate: Timestamp): Future[Seq[CheckIn]] = {
    db.run(
      checkIns
        .filter(_.createdAt >= startDate)
        .filter(_.createdAt <= endDate)
        .sortBy(_.createdAt.desc)
        .result
    )
  }

  def findByRoomId(roomId: String, limit: Int = 100, offset: Int = 0): Future[Seq[CheckIn]] = {
    db.run(
      checkIns
        .filter(_.roomId === roomId)
        .sortBy(_.createdAt.desc)
        .drop(offset)
        .take(limit)
        .result
    )
  }

  def findByStatus(status: String, limit: Int = 100, offset: Int = 0): Future[Seq[CheckIn]] = {
    db.run(
      checkIns
        .filter(_.status === status)
        .sortBy(_.createdAt.desc)
        .drop(offset)
        .take(limit)
        .result
    )
  }


  // Statistics methods
  def countAll(): Future[Int] = {
    db.run(checkIns.length.result)
  }

  def countByHotel(hotelId: String): Future[Int] = {
    db.run(checkIns.filter(_.hotelId === hotelId).length.result)
  }

  def countActive(): Future[Int] = {
    db.run(checkIns.filter(_.status === "ACTIVE").length.result)
  }

  def countActiveByHotel(hotelId: String): Future[Int] = {
    db.run(checkIns.filter(_.hotelId === hotelId).filter(_.status === "ACTIVE").length.result)
  }

  def countByStatus(status: String): Future[Int] = {
    db.run(checkIns.filter(_.status === status).length.result)
  }

  def countByStatusAndHotel(status: String, hotelId: String): Future[Int] = {
    db.run(checkIns.filter(_.hotelId === hotelId).filter(_.status === status).length.result)
  }



  def findActiveByRoomId(roomId: String): Future[Option[CheckIn]] = {
    db.run(
      checkIns
        .filter(_.roomId === roomId)
        .filter(_.status === "CONFIRMED")
        .result
        .headOption
    )
  }


}

