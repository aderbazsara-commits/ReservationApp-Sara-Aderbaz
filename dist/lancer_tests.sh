#!/bin/sh
cd "$(dirname "$0")" && java -cp ReservationServer.jar reservation.test.ReservationTests
