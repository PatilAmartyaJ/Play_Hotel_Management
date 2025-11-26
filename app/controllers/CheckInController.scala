package controllers

import Requests.{CheckInRequest, DateRangeRequest}
import models.CheckIn
import services.CheckInService
import play.api.libs.json._
import play.api.mvc._
import util._
import javax.inject._
import scala.concurrent.{ExecutionContext, Future}
import java.sql.Timestamp
import java.time.{LocalDate, LocalDateTime}




@Singleton
class CheckInController @Inject()(
                                   cc: ControllerComponents,
                                   checkInService: CheckInService
                                 )(implicit ec: ExecutionContext) extends AbstractController(cc) {
  import JSONSchemas.CheckInJson._

  implicit val timestampFormat: Format[Timestamp] = new Format[Timestamp] {
    def writes(ts: Timestamp): JsValue = JsNumber(ts.getTime)

    def reads(json: JsValue): JsResult[Timestamp] = json match {
      case JsNumber(n) => JsSuccess(new Timestamp(n.toLong))
      case _ => JsError("Expected number for timestamp")
    }
  }
  implicit val checkInRequestFormat: OFormat[CheckInRequest] = Json.format[CheckInRequest]
  implicit val dateRangeRequestFormat: OFormat[DateRangeRequest] = Json.format[DateRangeRequest]
  implicit val checkInFormat: OFormat[CheckIn] = Json.format[CheckIn]



  def checkIn(hotelId: String): Action[JsValue] = Action.async(parse.json) { request =>
    request.body.validate[CheckInRequest].fold(
      errors => Future.successful(
        BadRequest(Json.obj(
          "status" -> "error",
          "message" -> "Invalid request",
          "details" -> JsError.toJson(errors)
        ))
      ),
      checkInData => {
        val expectedTime = checkInData.expectedCheckInTime.map(ts => new Timestamp(ts))

        checkInService.checkIn(
          hotelId = hotelId,
          roomNumber = checkInData.roomNumber,
          guestId = checkInData.guestId,
          numberOfGuests = checkInData.numberOfGuests,
          depositAmount = checkInData.depositAmount,
          expectedCheckInTime = expectedTime,
          idDocumentType = checkInData.idDocumentType,
          idDocumentNumber = checkInData.idDocumentNumber,
          remarks = checkInData.remarks,
          handledByStaffId = checkInData.handledByStaffId
        ).map { checkIn: CheckIn =>

          Ok(Json.obj(
            "status" -> "success",
            "checkInId" -> checkIn.checkInId,
            "hotelId" -> checkIn.hotelId,
            "roomId" -> checkIn.roomId,
            "guestId" -> checkIn.guestId
          ))
        }.recover {
          case e: IllegalArgumentException =>
            NotFound(Json.obj("status" -> "error", "message" -> e.getMessage))
          case e =>
            e.printStackTrace()
            InternalServerError(Json.obj("status" -> "error", "message" -> "Internal server error"))
        }
      }
    )
  }

  // GET /api/checkins - Get all check-ins with pagination
  def getAllCheckIns(limit: Int = 100, offset: Int = 0): Action[AnyContent] = Action.async {
    println(s"📋 Fetching all check-ins with limit: $limit, offset: $offset")

    checkInService.getAllCheckIns(limit, offset).map { checkIns =>
      println(s"✅ Successfully fetched ${checkIns.length} check-ins")

      // Debug: Print first check-in to see the structure
      if (checkIns.nonEmpty) {
        println(s"🔍 First check-in sample: ${checkIns.head}")
      }

      Ok(Json.obj(
        "status" -> "success",
        "data" -> Json.toJson(checkIns),
        "total" -> checkIns.length,
        "limit" -> limit,
        "offset" -> offset
      ))
    }.recover {
      case e: Exception =>
        println(s"❌ Error fetching check-ins: ${e.getMessage}")
        e.printStackTrace()
        InternalServerError(Json.obj(
          "status" -> "error",
          "message" -> s"Failed to fetch check-ins: ${e.getMessage}"
        ))
    }
  }

  // GET /api/checkins/hotel/:hotelId - Get all check-ins for a specific hotel
  def getCheckInsByHotel(hotelId: String, limit: Int = 100, offset: Int = 0): Action[AnyContent] = Action.async {
    checkInService.getCheckInsByHotel(hotelId, limit, offset).map { checkIns =>
      Ok(Json.obj(
        "status" -> "success",
        "data" -> Json.toJson(checkIns),
        "total" -> checkIns.length
      ))
    }.recover {
      case e: Exception =>
        InternalServerError(Json.obj("status" -> "error", "message" -> s"Failed to fetch check-ins: ${e.getMessage}"))
    }
  }

  // GET /api/checkins/guest/:guestId - Get all check-ins for a specific guest
  def getCheckInsByGuest(guestId: String): Action[AnyContent] = Action.async {
    checkInService.getCheckInsByGuest(guestId).map { checkIns =>
      Ok(Json.obj(
        "status" -> "success",
        "data" -> Json.toJson(checkIns),
        "total" -> checkIns.length
      ))
    }.recover {
      case e: Exception =>
        InternalServerError(Json.obj("status" -> "error", "message" -> s"Failed to fetch guest check-ins: ${e.getMessage}"))
    }
  }

  // GET /api/checkins/active - Get all active check-ins
  def getActiveCheckIns(limit: Int = 100, offset: Int = 0): Action[AnyContent] = Action.async {
    checkInService.getActiveCheckIns(limit, offset).map { checkIns =>
      Ok(Json.obj(
        "status" -> "success",
        "data" -> Json.toJson(checkIns),
        "total" -> checkIns.length
      ))
    }.recover {
      case e: Exception =>
        InternalServerError(Json.obj("status" -> "error", "message" -> s"Failed to fetch active check-ins: ${e.getMessage}"))
    }
  }

  // POST /api/checkins/date-range - Get check-ins between certain dates
  def getCheckInsByDateRange: Action[JsValue] = Action.async(parse.json) { request =>
    request.body.validate[DateRangeRequest].fold(
      errors => Future.successful(
        BadRequest(Json.obj(
          "status" -> "error",
          "message" -> "Invalid date range",
          "details" -> JsError.toJson(errors)
        ))
      ),
      dateRange => {
        try {
          val startDate = Timestamp.valueOf(LocalDate.parse(dateRange.startDate).atStartOfDay())
          val endDate = Timestamp.valueOf(LocalDate.parse(dateRange.endDate).atTime(23, 59, 59))

          checkInService.getCheckInsByDateRange(startDate, endDate).map { checkIns =>
            Ok(Json.obj(
              "status" -> "success",
              "data" -> Json.toJson(checkIns),
              "total" -> checkIns.length,
              "startDate" -> dateRange.startDate,
              "endDate" -> dateRange.endDate
            ))
          }
        } catch {
          case e: Exception =>
            Future.successful(BadRequest(Json.obj("status" -> "error", "message" -> "Invalid date format. Use YYYY-MM-DD")))
        }
      }
    )
  }

  // GET /api/checkins/date-range?start=2024-01-01&end=2024-01-31 - Alternative query parameter version
  def getCheckInsByDateRangeQuery(startDate: String, endDate: String): Action[AnyContent] = Action.async {
    try {
      val start = Timestamp.valueOf(LocalDate.parse(startDate).atStartOfDay())
      val end = Timestamp.valueOf(LocalDate.parse(endDate).atTime(23, 59, 59))

      checkInService.getCheckInsByDateRange(start, end).map { checkIns =>
        Ok(Json.obj(
          "status" -> "success",
          "data" -> Json.toJson(checkIns),
          "total" -> checkIns.length,
          "startDate" -> startDate,
          "endDate" -> endDate
        ))
      }
    } catch {
      case e: Exception =>
        Future.successful(BadRequest(Json.obj("status" -> "error", "message" -> "Invalid date format. Use YYYY-MM-DD")))
    }
  }

  // GET /api/checkins/:checkInId - Get specific check-in by ID
  def getCheckInById(checkInId: String): Action[AnyContent] = Action.async {
    checkInService.getCheckInById(checkInId).map {
      case Some(checkIn) =>
        Ok(Json.obj(
          "status" -> "success",
          "data" -> Json.toJson(checkIn)
        ))
      case None =>
        NotFound(Json.obj("status" -> "error", "message" -> s"Check-in with ID $checkInId not found"))
    }.recover {
      case e: Exception =>
        InternalServerError(Json.obj("status" -> "error", "message" -> s"Failed to fetch check-in: ${e.getMessage}"))
    }
  }

  // GET /api/checkins/room/:roomId - Get check-ins for a specific room
  def getCheckInsByRoom(roomId: String, limit: Int = 100, offset: Int = 0): Action[AnyContent] = Action.async {
    checkInService.getCheckInsByRoom(roomId, limit, offset).map { checkIns =>
      Ok(Json.obj(
        "status" -> "success",
        "data" -> Json.toJson(checkIns),
        "total" -> checkIns.length
      ))
    }.recover {
      case e: Exception =>
        InternalServerError(Json.obj("status" -> "error", "message" -> s"Failed to fetch room check-ins: ${e.getMessage}"))
    }
  }

  // GET /api/checkins/status/:status - Get check-ins by status
  def getCheckInsByStatus(status: String, limit: Int = 100, offset: Int = 0): Action[AnyContent] = Action.async {
    checkInService.getCheckInsByStatus(status, limit, offset).map { checkIns =>
      Ok(Json.obj(
        "status" -> "success",
        "data" -> Json.toJson(checkIns),
        "total" -> checkIns.length
      ))
    }.recover {
      case e: Exception =>
        InternalServerError(Json.obj("status" -> "error", "message" -> s"Failed to fetch check-ins by status: ${e.getMessage}"))
    }
  }
}