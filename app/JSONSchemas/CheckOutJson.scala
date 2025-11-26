package JSONSchemas

import models.CheckOut
import play.api.libs.json.{Json, Writes}

object CheckOutJson {
  implicit val checkOutWrites: Writes[CheckOut] = Json.writes[CheckOut]
}
