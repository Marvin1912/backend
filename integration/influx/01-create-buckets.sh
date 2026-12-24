#!/bin/sh
# Wird vom InfluxDB-Image nach dem Setup ausgefuehrt. Der Bucket "costs" legt das Setup selbst an.
set -e
influx bucket create --name sensor_data --org "$DOCKER_INFLUXDB_INIT_ORG" --token "$DOCKER_INFLUXDB_INIT_ADMIN_TOKEN"
