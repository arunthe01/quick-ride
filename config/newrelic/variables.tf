variable "newrelic_account_id" {
  type        = number
  description = "New Relic account ID (from Account settings)"
}

variable "newrelic_api_key" {
  type        = string
  sensitive   = true
  description = "User API key with Alert Destinations / NerdGraph permissions"
}

variable "newrelic_region" {
  type        = string
  default     = "US"
  description = "US or EU"
}

variable "app_name" {
  type        = string
  default     = "QuickRide API"
  description = "Must match NEW_RELIC_APP_NAME on the Java agent"
}

variable "slow_response_seconds" {
  type        = number
  default     = 1.0
  description = "Alert when average API response time exceeds this (seconds)"
}

variable "slow_db_query_seconds" {
  type        = number
  default     = 0.5
  description = "Alert when average datastore operation exceeds this (seconds)"
}

variable "alert_email" {
  type        = string
  description = "Email address for alert notifications"
}
