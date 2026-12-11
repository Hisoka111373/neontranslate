package com.apkscode.neontranslate.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class ReflowTest {

    @Test
    fun `joins wrapped lines of one paragraph`() {
        val raw = "La casa de mi madre es muy\ngrande y tiene un jardin."
        assertEquals("La casa de mi madre es muy grande y tiene un jardin.", ImageTextRecognizer.reflow(raw))
    }

    @Test
    fun `keeps short lines and list items apart`() {
        val raw = "Menu\n- Sopa de tomate con albahaca fresca\n- Ensalada"
        assertEquals("Menu\n- Sopa de tomate con albahaca fresca\n- Ensalada", ImageTextRecognizer.reflow(raw))
    }

    @Test
    fun `repairs words split by hyphen`() {
        val raw = "Esto es una prueba de tra-\nduccion automatica"
        assertEquals("Esto es una prueba de traduccion automatica", ImageTextRecognizer.reflow(raw))
    }

    @Test
    fun `keeps paragraphs separated`() {
        val raw = "Primer parrafo termina aqui.\n\nSegundo parrafo empieza aqui."
        assertEquals("Primer parrafo termina aqui.\n\nSegundo parrafo empieza aqui.", ImageTextRecognizer.reflow(raw))
    }
}
