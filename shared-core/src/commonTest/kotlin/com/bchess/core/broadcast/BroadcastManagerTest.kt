package com.bchess.core.broadcast

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class BroadcastManagerTest {

    private class FakeTransport(
        override var isOpen: Boolean = true
    ) : BroadcastTransport {
        val sent = mutableListOf<String>()

        override fun send(line: String): Boolean {
            if (!isOpen) return false
            sent += line
            return true
        }

        override fun close() {
            isOpen = false
        }
    }

    private fun streamInfo() = BroadcastStreamInfo(
        streamId = "stream-1",
        broadcasterName = "S4moth",
        whiteName = "Blancas",
        blackName = "Negras",
        gameMode = "local",
        initialFen = "start",
        timeMs = 300_000L,
        incrementMs = 2_000L,
        startedAt = 1_000L
    )

    @Test
    fun codecRoundTripPreservesStartMessage() {
        val original = BroadcastStart(
            streamId = "stream-1",
            broadcasterName = "S4moth",
            whiteName = "Blancas",
            blackName = "Negras",
            gameMode = "p2p",
            initialFen = "start",
            timeMs = 300_000L,
            incrementMs = 2_000L,
            startedAt = 1_000L
        )

        val decoded = BroadcastCodec.decode(BroadcastCodec.encode(original))

        assertEquals(original, decoded)
    }

    @Test
    fun malformedLineIsIgnoredWithoutChangingState() {
        val transport = FakeTransport()
        val manager = BroadcastManager(transportProvider = { transport })

        manager.onLine("this is not json")

        assertEquals(BroadcastState.Idle, manager.state.value)
        assertTrue(transport.sent.isEmpty())
    }

    @Test
    fun broadcasterAcceptsSpectatorAndPublishesSnapshot() {
        val transport = FakeTransport()
        val snapshot = BroadcastSnapshot(
            streamId = "stream-1",
            fen = "current-fen",
            moves = listOf("e4", "e5"),
            ply = 2
        )
        val manager = BroadcastManager(
            transportProvider = { transport },
            snapshotProvider = { snapshot }
        )
        val config = BroadcastConfig(
            enabled = true,
            role = BroadcastRole.BROADCASTER,
            targets = setOf(BroadcastTarget.MOBILE)
        )

        assertTrue(manager.startBroadcast(streamInfo(), config))
        assertIs<BroadcastState.Live>(manager.state.value)

        manager.onMessage(
            SpectatorJoin(
                streamId = "stream-1",
                spectatorName = "Espectador 1",
                password = null,
                ts = 2_000L
            )
        )

        assertEquals(1, manager.spectatorCount)
        val ack = transport.sent
            .asSequence()
            .mapNotNull(BroadcastCodec::decode)
            .filterIsInstance<SpectatorJoinAck>()
            .firstOrNull()
        assertNotNull(ack)
        assertTrue(ack.accepted)
        assertEquals(snapshot, ack.snapshot)
        assertEquals(1, (manager.state.value as BroadcastState.Live).spectatorCount)
    }

    @Test
    fun broadcasterRejectsWrongPasswordWithoutAddingSpectator() {
        val transport = FakeTransport()
        val manager = BroadcastManager(transportProvider = { transport })
        val config = BroadcastConfig(
            enabled = true,
            role = BroadcastRole.BROADCASTER,
            targets = setOf(BroadcastTarget.MOBILE),
            password = "secreto"
        )

        assertTrue(manager.startBroadcast(streamInfo(), config))
        manager.onMessage(
            SpectatorJoin(
                streamId = "stream-1",
                spectatorName = "Intruso",
                password = "incorrecto",
                ts = 2_000L
            )
        )

        assertEquals(0, manager.spectatorCount)
        val ack = transport.sent
            .asSequence()
            .mapNotNull(BroadcastCodec::decode)
            .filterIsInstance<SpectatorJoinAck>()
            .firstOrNull()
        assertNotNull(ack)
        assertFalse(ack.accepted)
        assertEquals("Contraseña incorrecta", ack.reason)
    }

    @Test
    fun closedTransportReportsRecoverableErrorInsteadOfThrowing() {
        val transport = FakeTransport(isOpen = false)
        val manager = BroadcastManager(transportProvider = { transport })
        val config = BroadcastConfig(
            enabled = true,
            role = BroadcastRole.BROADCASTER,
            targets = setOf(BroadcastTarget.MOBILE)
        )

        assertFalse(manager.startBroadcast(streamInfo(), config))

        val state = assertIs<BroadcastState.Error>(manager.state.value)
        assertEquals("No hay canal de transmisión disponible", state.message)
    }

    @Test
    fun clockUpdateKeepsFenAndMoveHistory() {
        runBlocking {
            val transport = FakeTransport()
            val manager = BroadcastManager(transportProvider = { transport })
            val updates = Channel<BroadcastSnapshot>(Channel.UNLIMITED)
            val subscribed = CompletableDeferred<Unit>()
            val collector = launch {
                manager.events
                    .onSubscription { subscribed.complete(Unit) }
                    .collect { event ->
                        if (event is BroadcastEvent.GameUpdate) updates.send(event.snapshot)
                    }
            }
            // El flujo es sin replay: hay que esperar a que el recolector este
            // suscrito antes de emitir, o el evento se pierde.
            withTimeout(5_000) { subscribed.await() }

            manager.onMessage(
                BroadcastStart(
                    streamId = "stream-1",
                    broadcasterName = "S4moth",
                    whiteName = "Blancas",
                    blackName = "Negras",
                    gameMode = "local",
                    initialFen = "initial-fen",
                    timeMs = 300_000L,
                    incrementMs = 2_000L,
                    startedAt = 1_000L
                )
            )
            manager.onMessage(
                BroadcastMove(
                    streamId = "stream-1",
                    ply = 0,
                    from = 52,
                    to = 36,
                    san = "e4",
                    uci = "e2e4",
                    fen = "after-e4",
                    ts = 2_000L
                )
            )
            val afterMove = withTimeout(5_000) { updates.receive() }
            manager.onMessage(
                BroadcastClock(
                    streamId = "stream-1",
                    whiteMs = 299_000L,
                    blackMs = 300_000L,
                    sideToMove = "black",
                    paused = false,
                    ts = 3_000L
                )
            )
            val afterClock = withTimeout(5_000) { updates.receive() }

            assertEquals("after-e4", afterMove.fen)
            assertEquals(listOf("e4"), afterMove.moves)
            assertEquals("after-e4", afterClock.fen)
            assertEquals(listOf("e4"), afterClock.moves)
            assertEquals(299_000L, afterClock.whiteMs)
            assertEquals(300_000L, afterClock.blackMs)
            assertEquals("black", afterClock.sideToMove)

            collector.cancel()
            updates.close()
        }
    }

    @Test
    fun publishedMoveUsesCurrentPlyAndFen() {
        val transport = FakeTransport()
        val manager = BroadcastManager(
            transportProvider = { transport },
            now = { 5_000L }
        )
        val config = BroadcastConfig(
            enabled = true,
            role = BroadcastRole.BROADCASTER,
            targets = setOf(BroadcastTarget.MOBILE)
        )
        assertTrue(manager.startBroadcast(streamInfo(), config))

        manager.publishMove(
            ply = 0,
            from = 52,
            to = 36,
            san = "e4",
            uci = "e2e4",
            fen = "after-e4"
        )

        val move = transport.sent
            .asSequence()
            .mapNotNull(BroadcastCodec::decode)
            .filterIsInstance<BroadcastMove>()
            .firstOrNull()
        assertNotNull(move)
        assertEquals(0, move.ply)
        assertEquals("e2e4", move.uci)
        assertEquals("after-e4", move.fen)
        assertEquals(5_000L, move.ts)
    }
}
