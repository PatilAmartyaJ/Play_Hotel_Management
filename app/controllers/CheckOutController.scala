package controllers

import Requests.CheckOutRequest
import models.CheckOut
import play.api.libs.json.{JsError, JsValue, Json}
import play.api.mvc.{AbstractController, Action, ControllerComponents}
import services.{CheckOutService, RoomService}

import java.sql.Timestamp
import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class CheckOutController @Inject()(
                                    cc: ControllerComponents,
                                    checkOutService: CheckOutService,
                                    roomService: RoomService
                                  )(implicit ec: ExecutionContext) extends AbstractController(cc) {

  import JSONSchemas.CheckOutJson._

  def checkOut(): Action[JsValue] = Action.async(parse.json) { request =>
    // Parse JSON body
    request.body.validate[CheckOutRequest].fold(
      errors => Future.successful(
        BadRequest(Json.obj(
          "status" -> "error",
          "message" -> "Invalid request",
          "details" -> JsError.toJson(errors)
        ))
      ),
      checkOutData => {

        checkOutService.checkOut(
          hotelName = checkOutData.hotelName,
          roomNumber = checkOutData.roomNumber,
          guestId = checkOutData.guestId,
          actualCheckOutTime = checkOutData.actualCheckOutTime,
          expectedCheckOutTime = checkOutData.expectedCheckOutTime,
          totalRoomCharges = checkOutData.totalRoomCharges,
          additionalCharges = checkOutData.additionalCharges,
          discounts = checkOutData.discounts,
          finalAmount = checkOutData.finalAmount,
          paymentStatus = checkOutData.paymentStatus,
          paymentMethod = checkOutData.paymentMethod,
          handledByStaffId = checkOutData.handledByStaffId,
          remarks = checkOutData.remarks
        ).map { checkOut: CheckOut =>

          Ok(Json.obj(
            "status" -> "success",
            "checkOutId" -> checkOut.checkOutId,
            "checkInId" -> checkOut.checkInId,
            "roomId" -> checkOut.roomId,
            "guestId" -> checkOut.guestId,
            "actualCheckOutTime" -> checkOut.actualCheckOutTime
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
}
