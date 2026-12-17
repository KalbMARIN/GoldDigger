package com.practicum.golddigger.data.repository

import com.practicum.golddigger.data.remote.NbRbApi
import com.practicum.golddigger.data.remote.NbRbJson
import com.practicum.golddigger.domain.model.CurrencyCode
import com.practicum.golddigger.domain.model.CurrencyRate
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import java.math.BigDecimal
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class CurrencyRateRepositoryImplTest {

    private val server = MockWebServer()
    private lateinit var repository: CurrencyRateRepositoryImpl

    private val from = LocalDate.of(2026, 12, 10)
    private val to = LocalDate.of(2026, 12, 16)

    @Before
    fun setUp() {
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NbRbJson.converterFactory())
            .build()
            .create(NbRbApi::class.java)
        repository = CurrencyRateRepositoryImpl(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun json(body: String) = MockResponse().setBody(body).addHeader("Content-Type", "application/json")

    private val usd = """
        {"Cur_ID":431,"Cur_Code":"840","Date":"2026-12-16T00:00:00","Cur_Abbreviation":"USD",
         "Cur_Scale":1,"Cur_Name":"Доллар США","Cur_OfficialRate":3.0385}
    """.trimIndent()

    private val usdDynamics = """
        [
          {"Cur_ID":431,"Date":"2026-12-15T00:00:00","Cur_OfficialRate":3.0386},
          {"Cur_ID":431,"Date":"2026-12-14T00:00:00","Cur_OfficialRate":3.0241}
        ]
    """.trimIndent()

    @Test
    fun `current rate is read by currency code`() = runTest {
        server.enqueue(json(usd))

        assertEquals(
            Outcome.Success(CurrencyRate(LocalDate.of(2026, 12, 16), BigDecimal("3.0385"))),
            repository.getCurrentRate(CurrencyCode.USD),
        )
        assertEquals("/exrates/rates/USD?parammode=2", server.takeRequest().path)
    }

    @Test
    fun `an answer about another currency is a server error`() = runTest {
        server.enqueue(json(usd))

        assertEquals(Outcome.Failure(DomainError.Server), repository.getCurrentRate(CurrencyCode.EUR))
    }

    @Test
    fun `zero scale is a server error`() = runTest {
        server.enqueue(json(usd.replace("\"Cur_Scale\":1", "\"Cur_Scale\":0")))

        assertEquals(Outcome.Failure(DomainError.Server), repository.getCurrentRate(CurrencyCode.USD))
    }

    @Test
    fun `http 404 is a server error`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))

        assertEquals(Outcome.Failure(DomainError.Server), repository.getCurrentRate(CurrencyCode.USD))
    }

    @Test
    fun `malformed json is a server error`() = runTest {
        server.enqueue(json("{not json"))

        assertEquals(Outcome.Failure(DomainError.Server), repository.getCurrentRate(CurrencyCode.USD))
    }

    @Test
    fun `disconnect is a network error`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        assertEquals(Outcome.Failure(DomainError.Network), repository.getCurrentRate(CurrencyCode.USD))
    }

    @Test
    fun `history uses the id from the current rate and is sorted`() = runTest {
        server.enqueue(json(usd))
        server.enqueue(json(usdDynamics))

        val outcome = repository.getRateHistory(CurrencyCode.USD, from, to)

        assertEquals(
            Outcome.Success(
                listOf(
                    PricePoint(LocalDate.of(2026, 12, 14), BigDecimal("3.0241")),
                    PricePoint(LocalDate.of(2026, 12, 15), BigDecimal("3.0386")),
                ),
            ),
            outcome,
        )
        assertEquals("/exrates/rates/USD?parammode=2", server.takeRequest().path)
        assertEquals(
            "/exrates/rates/dynamics/431?startdate=2026-12-10&enddate=2026-12-16",
            server.takeRequest().path,
        )
    }

    @Test
    fun `history is divided by the scale of the currency`() = runTest {
        server.enqueue(json(usd.replace("\"Cur_Scale\":1", "\"Cur_Scale\":100").replace("3.0385", "303.85")))
        server.enqueue(json("""[{"Cur_ID":431,"Date":"2026-12-15T00:00:00","Cur_OfficialRate":303.86}]"""))

        val points = (repository.getRateHistory(CurrencyCode.USD, from, to) as Outcome.Success).value

        assertEquals(0, BigDecimal("3.0386").compareTo(points.single().pricePerGram))
    }

    @Test
    fun `a known currency does not ask for the current rate again`() = runTest {
        server.enqueue(json(usd))
        server.enqueue(json(usdDynamics))
        server.enqueue(json(usdDynamics))

        repository.getRateHistory(CurrencyCode.USD, from, to)
        repository.getRateHistory(CurrencyCode.USD, from, to)

        assertEquals(3, server.requestCount)
        server.takeRequest()
        server.takeRequest()
        assertEquals(
            "/exrates/rates/dynamics/431?startdate=2026-12-10&enddate=2026-12-16",
            server.takeRequest().path,
        )
    }

    @Test
    fun `a failed current rate fails the history`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))

        assertEquals(Outcome.Failure(DomainError.Server), repository.getRateHistory(CurrencyCode.USD, from, to))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a failed dynamics request is reported`() = runTest {
        server.enqueue(json(usd))
        // DISCONNECT_AT_START only works on a fresh connection; this request reuses the first one.
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))

        assertEquals(Outcome.Failure(DomainError.Network), repository.getRateHistory(CurrencyCode.USD, from, to))
    }

    // NBRB answers at most 365 days of dynamics per request, counted from startdate.
    @Test
    fun `five years of history are asked for in windows of 365 days and joined`() = runTest {
        val windowStarts = mutableListOf<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                if (!path.startsWith("/exrates/rates/dynamics/")) return json(usd)
                val start = request.requestUrl!!.queryParameter("startdate")!!
                val end = request.requestUrl!!.queryParameter("enddate")!!
                synchronized(windowStarts) { windowStarts += "$start..$end" }
                return json("""[{"Cur_ID":431,"Date":"${end}T00:00:00","Cur_OfficialRate":3.0}]""")
            }
        }

        val outcome = repository.getRateHistory(CurrencyCode.USD, LocalDate.of(2021, 12, 17), LocalDate.of(2026, 12, 17))

        assertEquals(
            listOf(
                "2021-12-17..2022-12-16",
                "2022-12-17..2023-12-16",
                "2023-12-17..2024-12-15",
                "2024-12-16..2025-12-15",
                "2025-12-16..2026-12-15",
                "2026-12-16..2026-12-17",
            ),
            windowStarts.sorted(),
        )
        assertEquals(
            listOf(
                LocalDate.of(2022, 12, 16),
                LocalDate.of(2023, 12, 16),
                LocalDate.of(2024, 12, 15),
                LocalDate.of(2025, 12, 15),
                LocalDate.of(2026, 12, 15),
                LocalDate.of(2026, 12, 17),
            ),
            (outcome as Outcome.Success).value.map { it.date },
        )
    }

    @Test
    fun `one year and a day fits into two requests`() = runTest {
        server.enqueue(json(usd))
        server.enqueue(json("[]"))
        server.enqueue(json("[]"))

        repository.getRateHistory(CurrencyCode.USD, LocalDate.of(2025, 12, 17), LocalDate.of(2026, 12, 17))

        server.takeRequest()
        val paths = setOf(server.takeRequest(1, TimeUnit.SECONDS)?.path, server.takeRequest(1, TimeUnit.SECONDS)?.path)
        assertEquals(
            setOf(
                "/exrates/rates/dynamics/431?startdate=2025-12-17&enddate=2026-12-16",
                "/exrates/rates/dynamics/431?startdate=2026-12-17&enddate=2026-12-17",
            ),
            paths,
        )
    }
}
