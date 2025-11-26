package Requests

import play.api.libs.json.{Json, OWrites, Reads}

case class DateRangeRequest(
                             startDate: String,
                             endDate: String
                           )
object DateRangeRequest {
  implicit val reads: Reads[DateRangeRequest] = Json.reads[DateRangeRequest]
  implicit val writes: OWrites[DateRangeRequest] = Json.writes[DateRangeRequest]
}