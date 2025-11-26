package controllers

import play.api.libs.json.{JsValue, Json}
import play.api.mvc.{AbstractController, Action, ControllerComponents}
import services.{HotelService, KafkaProducerService}

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class KafkaController @Inject()(
                                 cc: ControllerComponents,
                                 hotelService: HotelService,
                                 kafkaProdService:KafkaProducerService
                               )(implicit ec: ExecutionContext) extends AbstractController(cc) {

  def sendBookingEvent: Action[JsValue] = Action.async(parse.json) { request =>
    val checkInId  = (request.body \ "checkInId").asOpt[String]
    val checkOutId = (request.body \ "checkOutId").asOpt[String]

    (checkInId, checkOutId) match {

      // Case 1: checkInId present → send booking event
      case (Some(inId), _) =>
        kafkaProdService.processBookingEvent(inId).map {
          case Right(msg) =>
            Ok(Json.obj(
              "status" -> "success",
              "message" -> "Kafka booking event sent successfully",
              "kafkaPayload" -> msg
            ))
          case Left(error) =>
            NotFound(Json.obj(
              "status" -> "error",
              "message" -> error
            ))
        }

      // Case 2: checkOutId present → send checkout event
      case (_, Some(outId)) =>
        kafkaProdService.processCheckOutEvent(outId).map {
          case Right(msg) =>
            Ok(Json.obj(
              "status" -> "success",
              "message" -> "Kafka check-out event sent successfully",
              "kafkaPayload" -> msg
            ))
          case Left(error) =>
            NotFound(Json.obj(
              "status" -> "error",
              "message" -> error
            ))
        }

      // Case 3: Neither present → reject request
      case _ =>
        Future.successful(BadRequest(Json.obj(
          "status" -> "error",
          "message" -> "Missing 'checkInId' or 'checkOutId' in request body"
        )))
    }
  }


}
