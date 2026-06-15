# New Relic alert policy for QuickRide API performance.
#
# Setup:
#   1. Sign up at https://newrelic.com (100 GB free tier for new accounts).
#   2. Copy your license key into .env as NEW_RELIC_LICENSE_KEY.
#   3. Create a User API key (Administration → API keys).
#   4. cp terraform.tfvars.example terraform.tfvars and fill in values.
#   5. terraform -chdir=config/newrelic init && terraform -chdir=config/newrelic apply

resource "newrelic_notification_destination" "email" {
  name = "QuickRide alerts"
  type = "EMAIL"

  property {
    key   = "email"
    value = var.alert_email
  }
}

resource "newrelic_notification_channel" "email" {
  name           = "QuickRide email"
  type           = "EMAIL"
  destination_id = newrelic_notification_destination.email.id
  product        = "IINT"

  property {
    key   = "subject"
    value = "{{ issueTitle }}"
  }
}

resource "newrelic_alert_policy" "quickride_api" {
  name                = "QuickRide API Performance"
  incident_preference = "PER_CONDITION_AND_TARGET"
}

resource "newrelic_nrql_alert_condition" "slow_api_response" {
  policy_id                   = newrelic_alert_policy.quickride_api.id
  type                        = "static"
  name                        = "Slow API response time"
  description                 = "Average transaction duration exceeds threshold — investigate bottlenecks in APM"
  enabled                     = true
  violation_time_limit_seconds = 259200

  nrql {
    query = "SELECT average(duration) FROM Transaction WHERE appName = '${var.app_name}'"
  }

  critical {
    operator              = "above"
    threshold             = var.slow_response_seconds
    threshold_duration    = 300
    threshold_occurrences = "all"
  }

  fill_option        = "none"
  aggregation_window = 60
  aggregation_method = "event_flow"
  aggregation_delay  = 120
  slide_by           = 30
}

resource "newrelic_nrql_alert_condition" "slow_api_p95" {
  policy_id                   = newrelic_alert_policy.quickride_api.id
  type                        = "static"
  name                        = "High p95 API latency"
  description                 = "95th percentile latency spike under load"
  enabled                     = true
  violation_time_limit_seconds = 259200

  nrql {
    query = "SELECT percentile(duration, 95) FROM Transaction WHERE appName = '${var.app_name}'"
  }

  critical {
    operator              = "above"
    threshold             = var.slow_response_seconds * 2
    threshold_duration    = 300
    threshold_occurrences = "all"
  }

  fill_option        = "none"
  aggregation_window = 60
  aggregation_method = "event_flow"
  aggregation_delay  = 120
}

resource "newrelic_nrql_alert_condition" "slow_database_queries" {
  policy_id                   = newrelic_alert_policy.quickride_api.id
  type                        = "static"
  name                        = "Slow database queries"
  description                 = "MySQL/Hibernate queries exceeding threshold — check APM datastore tab"
  enabled                     = true
  violation_time_limit_seconds = 259200

  nrql {
    query = "SELECT average(duration) FROM DatastoreOperation WHERE appName = '${var.app_name}' AND `datastoreType` = 'MySQL'"
  }

  critical {
    operator              = "above"
    threshold             = var.slow_db_query_seconds
    threshold_duration    = 300
    threshold_occurrences = "all"
  }

  fill_option        = "none"
  aggregation_window = 60
  aggregation_method = "event_flow"
  aggregation_delay  = 120
}

resource "newrelic_nrql_alert_condition" "high_error_rate" {
  policy_id                   = newrelic_alert_policy.quickride_api.id
  type                        = "static"
  name                        = "High API error rate"
  description                 = "Elevated 5xx error rate on QuickRide API"
  enabled                     = true
  violation_time_limit_seconds = 259200

  nrql {
    query = "SELECT percentage(count(*), WHERE error IS true) FROM Transaction WHERE appName = '${var.app_name}'"
  }

  critical {
    operator              = "above"
    threshold             = 5
    threshold_duration    = 300
    threshold_occurrences = "all"
  }

  fill_option        = "none"
  aggregation_window = 60
  aggregation_method = "event_flow"
  aggregation_delay  = 120
}

resource "newrelic_workflow" "quickride_alerts" {
  name                  = "QuickRide API alerts"
  muting_rules_handling = "DONT_NOTIFY_FULLY_MUTED_ISSUES"

  issues_filter {
    name = "QuickRide policy filter"
    type = "FILTER"

    predicate {
      attribute = "labels.policyIds"
      operator  = "EXACTLY_MATCHES"
      values    = [newrelic_alert_policy.quickride_api.id]
    }
  }

  destination {
    channel_id = newrelic_notification_channel.email.id
  }
}
