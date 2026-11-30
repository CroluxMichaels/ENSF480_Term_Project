# ENSF 480 Flight Reservation System

## Getting started

1. Start MySQL 8 and connect to it in MySQL Workbench. Run `AIRLINEDATA_Demo_Cases.sql` to load the sample accounts, flights, and bookings. **Run it on a demo setup only. The script deletes and recreates `AIRLINEDATA`.**
2. Open the project in IntelliJ IDEA and set the project SDK to **JDK 21**. If IntelliJ can't find the MySQL driver, add the Connector/J JAR from `lib/` as a module dependency.
3. Open `Data/DatabaseConnection.java` and enter your MySQL username and password. The default address is `localhost:3306`. In the JDBC URL, use the database name exactly as it appears in Workbench, including capitalization.
4. Run the `main` method in `UI/LoginInterface.java`. Sign in with one of the accounts below and the app will open that role's dashboard.

## Demo logins

| Role | Name | Username | Password |
| --- | --- | --- | --- |
| Customer | Iris Lane | `iris.lane` | `Harbour11!` |
| Airline agent | Tess Ward | `tess.ward` | `Counter21!` |
| Administrator | Omar Bell | `omar.bell` | `Schedule31!` |

## Customer

1. Sign in as Iris and open **Search Flights**. Try `YHZ` to `YYT` on `2027-02-10`. You should see flight **TC410**. You can leave the airline code blank or enter `TC`.
2. When you're ready to book, go to **My Bookings → Create Booking**. Search for the same flight, select it, then click **Choose Seat** and confirm an available seat.
3. Back in **My Bookings**, select a reservation to change it, cancel it, or pay. When you first load the demo data, **#151** is unpaid, **#51** and **#155** are paid, and **#153** is cancelled.
4. To try a payment, pick **#151**, click **Proceed to Payment**, and choose **Credit Card**. Enter reservation `151`, amount `200.00`, test card `4111111111111111`, any future expiry in `MM/YY` format, and CVV `123`.

## Airline agent

1. Sign in as Tess, enter `iris.lane` in **Name or email**, and click **Find Customer**. Pick Iris under **Matches**. The demo assigns both Iris Lane and Eli Roy to Tess.
2. Click **Create Booking** to book for the selected customer. For an existing reservation, select it and use **Manage Booking** or **Proceed to Payment**. The dashboard also has **Add Customer**, **Edit Profile**, and **Save Preference** for customer account tasks.

## Administrator

1. Sign in as Omar. Start with **View All Flights**, **View Routes**, or **View Aircraft** to see the demo data.
2. Try **Add Route** with `YYZ` as the origin and `YQM` as the destination. If `YYZ` isn't in the database yet, enter `Toronto` and `Toronto Pearson International Airport` when prompted. You'll see the new route the next time you open **Add Flight**.
3. To try **Add Aircraft**, use tail number `C-DEMO`, airline `TC`, and model `Dash 8`.
4. In **Add Flight**, enter a flight number, choose a route and aircraft, and fill in the UTC departure and arrival times, fare, and seat capacity. Leave **Available for booking** selected if you want customers and agents to be able to book it.
5. To try **Remove Flight**, select the flight you just added before anyone books it. The app blocks removal if a booking record exists for that flight.

Click **Log Out** to switch roles. If the sample flights have already departed, sign in as Omar and add a future flight before trying a new booking.
