package com.practicum.golddigger.data.repository

import app.cash.turbine.test
import com.practicum.golddigger.data.remote.NbRbApi
import com.practicum.golddigger.data.remote.NbRbJson
import com.practicum.golddigger.domain.model.MetalType
import com.practicum.golddigger.domain.model.PricePoint
import com.practicum.golddigger.domain.result.DomainError
import com.practicum.golddigger.domain.result.Outcome
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import java.math.BigDecimal
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class MarketRateRepositoryImplTest {

    private val server = MockWebServer()
    private lateinit var repository: MarketRateRepositoryImpl

    private val from = LocalDate.of(2026, 11, 29)
    private val to = LocalDate.of(2026, 12, 4)

    @Before
    fun setUp() {
        server.start()
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NbRbJson.converterFactory())
            .build()
            .create(NbRbApi::class.java)
        repository = MarketRateRepositoryImpl(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun json(body: String) = MockResponse().setBody(body).addHeader("Content-Type", "application/json")

    private val twoDays = """
        [
          {"Date":"2026-12-03T00:00:00","MetalId":0,"Value":100.5},
          {"Date":"2026-12-02T00:00:00","MetalId":0,"Value":99.0}
        ]
    """.trimIndent()

    @Test
    fun `latest rate is last point of range`() = runTest {
        server.enqueue(json(twoDays))

        val outcome = repository.refreshLatestRate(MetalType.GOLD, from, to)

        assertEquals(Outcome.Success(Unit), outcome)
        repository.observeLatestRate(MetalType.GOLD).test {
            assertEquals(BigDecimal.valueOf(100.5), awaitItem())
        }
        assertEquals(
            "/bankingots/prices/0?startDate=2026-11-29&endDate=2026-12-04",
            server.takeRequest().path,
        )
    }

    @Test
    fun `rate is absent before first refresh`() = runTest {
        repository.observeLatestRate(MetalType.SILVER).test {
            assertEquals(null, awaitItem())
        }
    }

    @Test
    fun `empty response is no data and keeps previous rate`() = runTest {
        server.enqueue(json(twoDays))
        server.enqueue(json("[]"))
        repository.refreshLatestRate(MetalType.GOLD, from, to)

        val outcome = repository.refreshLatestRate(MetalType.GOLD, from, to)

        assertEquals(Outcome.Failure(DomainError.NoData), outcome)
        repository.observeLatestRate(MetalType.GOLD).test {
            assertEquals(BigDecimal.valueOf(100.5), awaitItem())
        }
    }

    @Test
    fun `http 500 is server error`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))

        assertEquals(
            Outcome.Failure(DomainError.Server),
            repository.refreshLatestRate(MetalType.GOLD, from, to),
        )
    }

    @Test
    fun `malformed json is server error`() = runTest {
        server.enqueue(json("{not json"))

        assertEquals(
            Outcome.Failure(DomainError.Server),
            repository.refreshLatestRate(MetalType.GOLD, from, to),
        )
    }

    @Test
    fun `html body is server error`() = runTest {
        server.enqueue(MockResponse().setBody("<html>maintenance</html>").addHeader("Content-Type", "text/html"))

        assertEquals(
            Outcome.Failure(DomainError.Server),
            repository.refreshLatestRate(MetalType.GOLD, from, to),
        )
    }

    @Test
    fun `truncated json is server error`() = runTest {
        server.enqueue(json("""[{"Date":"2026-12-04T00:00:00","MetalId":0,"""))

        assertEquals(
            Outcome.Failure(DomainError.Server),
            repository.refreshLatestRate(MetalType.GOLD, from, to),
        )
    }

    @Test
    fun `wrong json shape is server error`() = runTest {
        server.enqueue(json("""{"Date":"2026-12-03T00:00:00"}"""))

        assertEquals(
            Outcome.Failure(DomainError.Server),
            repository.getPriceHistory(MetalType.GOLD, from, to),
        )
    }

    @Test
    fun `empty body is server error`() = runTest {
        server.enqueue(json(""))

        assertEquals(
            Outcome.Failure(DomainError.Server),
            repository.getPriceHistory(MetalType.GOLD, from, to),
        )
    }

    @Test
    fun `non numeric value is server error`() = runTest {
        server.enqueue(json("""[{"Date":"2026-12-03T00:00:00","MetalId":0,"Value":"abc"}]"""))

        assertEquals(
            Outcome.Failure(DomainError.Server),
            repository.getPriceHistory(MetalType.GOLD, from, to),
        )
    }

    @Test
    fun `unknown fields are ignored`() = runTest {
        server.enqueue(
            json("""[{"Date":"2026-12-03T00:00:00","MetalId":0,"Value":100.5,"Currency":{"Code":933}}]"""),
        )

        assertEquals(
            Outcome.Success(listOf(PricePoint(LocalDate.of(2026, 12, 3), BigDecimal.valueOf(100.5)))),
            repository.getPriceHistory(MetalType.GOLD, from, to),
        )
    }

    @Test
    fun `point without value is skipped`() = runTest {
        server.enqueue(
            json(
                """
                [
                  {"Date":"2026-12-02T00:00:00","MetalId":0},
                  {"Date":"2026-12-03T00:00:00","MetalId":0,"Value":100.5}
                ]
                """.trimIndent(),
            ),
        )

        assertEquals(
            Outcome.Success(listOf(PricePoint(LocalDate.of(2026, 12, 3), BigDecimal.valueOf(100.5)))),
            repository.getPriceHistory(MetalType.GOLD, from, to),
        )
    }

    @Test
    fun `disconnect is network error`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        assertEquals(
            Outcome.Failure(DomainError.Network),
            repository.refreshLatestRate(MetalType.GOLD, from, to),
        )
    }

    @Test
    fun `history returns sorted points`() = runTest {
        server.enqueue(json(twoDays))

        val outcome = repository.getPriceHistory(MetalType.GOLD, from, to)

        assertEquals(
            Outcome.Success(
                listOf(
                    PricePoint(LocalDate.of(2026, 12, 2), BigDecimal.valueOf(99.0)),
                    PricePoint(LocalDate.of(2026, 12, 3), BigDecimal.valueOf(100.5)),
                ),
            ),
            outcome,
        )
    }

    @Test
    fun `history requests the metal id of the metal type`() = runTest {
        server.enqueue(json("[]"))

        repository.getPriceHistory(MetalType.PLATINUM, from, to)

        assertEquals(
            "/bankingots/prices/2?startDate=2026-11-29&endDate=2026-12-04",
            server.takeRequest().path,
        )
    }

    @Test
    fun `cancelled refresh does not update rate and is not an error`() = runBlocking {
        server.enqueue(json(twoDays))
        repository.refreshLatestRate(MetalType.GOLD, from, to)
        server.takeRequest()
        server.enqueue(
            json("""[{"Date":"2026-12-04T00:00:00","MetalId":0,"Value":200.0}]""")
                .setBodyDelay(1, TimeUnit.SECONDS),
        )

        var result: Outcome<Unit>? = null
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            result = repository.refreshLatestRate(MetalType.GOLD, from, to)
        }
        assertNotNull(server.takeRequest(5, TimeUnit.SECONDS))
        withTimeout(2_000) { job.cancelAndJoin() }

        assertTrue(job.isCancelled)
        assertNull(result)
        withTimeout(2_000) {
            repository.observeLatestRate(MetalType.GOLD).test {
                assertEquals(BigDecimal.valueOf(100.5), awaitItem())
            }
        }
    }
}
