package util

import play.api.libs.json.{Format, JsError, JsNumber, JsResult, JsSuccess, JsValue}

import java.sql.Timestamp

object JSONFormats {
  implicit val timestampFormat: Format[Timestamp] = new Format[Timestamp] {
    def writes(ts: Timestamp): JsValue = JsNumber(ts.getTime)

    def reads(json: JsValue): JsResult[Timestamp] = json match {
      case JsNumber(n) => JsSuccess(new Timestamp(n.toLong))
      case _ => JsError("Expected number for timestamp")
    }
  }


}
