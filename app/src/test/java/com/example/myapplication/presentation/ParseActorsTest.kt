package com.example.myapplication.presentation

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ParseActorsTest {

    @Test
    fun `parses actors with optional fields`() {
        val actors = parseActors(
            """[
                {"name": "Light",
                 "swipeLeft": {"topic": "light", "payload": "OFF", "icon": "nightlight"},
                 "actions": [{"label": "On", "topic": "light", "payload": "ON"}]},
                {"name": "Empty"}
            ]"""
        )
        assertEquals(
            listOf(
                ActorConfig(
                    name = "Light",
                    swipeLeft = SwipeAction("light", "OFF", "nightlight"),
                    swipeRight = null,
                    actions = listOf(ActionConfig("On", null, "light", "ON"))
                ),
                ActorConfig("Empty", null, null, emptyList())
            ),
            actors
        )
    }

    @Test
    fun `invalid configs throw`() {
        listOf("", "{}", """[{"actions": []}]""").forEach {
            assertThrows(JSONException::class.java) { parseActors(it) }
        }
    }
}
