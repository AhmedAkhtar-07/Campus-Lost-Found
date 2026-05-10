================================================================================
Campus Lost & Found Manager — Item Bartering & Auctioning
SE2004 Project · Team 5 · BSE-4A · FAST-NUCES
================================================================================


SECTION 1 — BUILDING AND RUNNING THE APPLICATION
--------------------------------------------------------------------------------

The system has three pieces:
  * A MySQL database
  * A Spring Boot backend (Java 17)
  * A React frontend (Vite)

The easiest way to run everything is with Docker Desktop. Docker boots the
database and the backend in containers, and you only need to start the
frontend by hand.

What you need installed first:
  1. Docker Desktop                  — https://www.docker.com/products/docker-desktop
  2. Node.js 18 or higher (with npm) — https://nodejs.org
  3. (Optional) Java 17 + Maven      — only if you want to run the backend
                                       directly instead of inside Docker.


--- ON A MAC ---------------------------------------------------------------------

Step 1. Open Docker Desktop and wait until it says "Docker Desktop is running"
        in the menu bar.

Step 2. Open Terminal and go to the project folder. For example:
            cd ~/Projects/lostfound

Step 3. Start MySQL and the backend together:
            docker compose up -d --build

        This will:
          - Pull the MySQL 8.4 image (first time only).
          - Build the backend Docker image from /backend/Dockerfile.
          - Start MySQL on   localhost:3307
          - Start the backend on http://localhost:8080

        You can check both containers are up with:
            docker compose ps

Step 4. Open a second Terminal window. Go into the frontend folder, install
        the JavaScript dependencies, and start the dev server:
            cd ~/Projects/lostfound/frontend
            npm install
            npm run dev

        Vite will print a line like:
            ➜  Local: http://localhost:5173/

Step 5. Open http://localhost:5173 in any browser (Chrome / Safari / Firefox).

Step 6. Log in. There are three ways:

        (a) The seeded admin account (already in the DB):
              email:    admin@lostfound.local
              password: admin123

        (b) Click "Create an account" and register a new student.

        (c) Click "Continue with Google" — first-time sign-ins
            automatically create a student account.

Step 7. To stop everything when you're done, run from the project root:
            docker compose down

        To restart later just run "docker compose up -d" again — the database
        keeps its data because it lives in a Docker volume.


Common things you may want to do:
    Tail backend logs:                  docker compose logs -f backend
    Tail database logs:                 docker compose logs -f db
    Rebuild backend after a code change: docker compose up -d --build backend
    Reset the database (wipes all data!): docker compose down -v && docker compose up -d


--- ON WINDOWS -------------------------------------------------------------------

[describe here]


SECTION 2 — DESIGN PATTERNS USED
--------------------------------------------------------------------------------

Two of the patterns from the given list (Singleton, Factory, Composite,
Adapter, Template, Observer) genuinely show up in this codebase:


1) Singleton — used (via the Spring framework)
   ----------------------------------------------------------------
   Every back-end service in the project is annotated with @Service or
   @Component (for example AuthService, MailService, JwtService,
   NotificationService, ModerationLogService, BarterService,
   AuctionService, ActivityService, StripeService, PasswordResetService).

   Spring's default bean scope is "singleton", which means Spring creates
   exactly ONE instance of each of these classes when the application
   starts and then re-uses that same instance everywhere it is needed.
   We never write `new AuthService(...)` in our code — Spring hands us
   the single shared instance through its dependency injection.

   So Singleton IS used in the project, just via the framework rather
   than being hand-rolled with a private constructor and getInstance().


2) Factory — used (static factory methods on DTO classes)
   ----------------------------------------------------------------
   Throughout the backend, the data-transfer objects (DTOs) that the API
   sends to the frontend expose a static factory method called .from(...)
   which knows how to build the DTO out of a JPA entity.

   Examples (there are around 19 of these in total):
       BarterListingResponse.from(listing)
       AuctionSummary.from(auction)
       AuctionDetailResponse.from(auction, viewer)
       ModerationLogEntry.from(log)
       UserResponse.from(user)
       AdminUserResponse.from(user, reportCount, ...)
       BarterOfferSummary.from(offer)

   This is the "Static Factory Method" form of the Factory pattern:
   instead of letting every caller construct DTOs manually with `new`
   (and risk forgetting a field), the entity-to-DTO conversion lives in
   one place inside the DTO class. It also keeps the conversion logic
   close to the data shape it produces, which makes the code easier to
   read for new contributors.


3) Composite, Adapter, Template, Observer — not applied
   ----------------------------------------------------------------
   None of these four are deliberately used in the project:

   * Composite — there's no tree-of-objects-treated-as-one structure.
     Lost reports, barter listings and auctions are flat records, not
     a recursive hierarchy.

   * Adapter — we don't have two incompatible interfaces being bridged
     by a wrapper class. The Stripe and Google API libraries we use
     already expose nice Java interfaces, and we call them directly.

   * Template — no abstract class with a fixed skeleton method that
     subclasses fill in. Our services are concrete and not subclassed.

   * Observer — notifications are sent by direct method calls
     (NotificationService.notify(...)) at the exact moment the
     interesting thing happens. There is no event-bus / publish-
     subscribe layer that would make this a true Observer.


SECTION 3 — USE CASES / FEATURES NOT IMPLEMENTED END-TO-END
--------------------------------------------------------------------------------

All major use cases and core features identified in the project proposal
and Phase 2 documentation were implemented and tested end-to-end at the
time of submission.


SECTION 4 — KNOWN BUGS
--------------------------------------------------------------------------------

No known bugs were identified during system testing at the time of
submission. All use cases were tested successfully.


================================================================================
END OF README
================================================================================
