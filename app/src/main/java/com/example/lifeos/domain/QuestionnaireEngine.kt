package com.example.lifeos.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

object QuestionnaireEngine {
    private val json = Json { ignoreUnknownKeys = true }

    private fun toDouble(el: JsonElement?): Double? {
        val prim = el as? JsonPrimitive ?: return null
        prim.doubleOrNull?.let { if (it.isFinite()) return it }
        val text = prim.contentOrNull?.trim() ?: return null
        if (text.isEmpty()) return null
        return text.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private fun elementEquals(a: JsonElement?, b: JsonElement?): Boolean {
        val an = toDouble(a)
        val bn = toDouble(b)
        if (an != null && bn != null) return an == bn
        if (a is JsonPrimitive && b is JsonPrimitive) {
            val ab = a.booleanOrNull
            val bb = b.booleanOrNull
            if (ab != null && bb != null) return ab == bb
            return a.contentOrNull == b.contentOrNull
        }
        return a == b
    }

    fun isBlankAnswer(value: JsonElement?): Boolean = when (value) {
        null, JsonNull -> true
        is JsonArray -> value.isEmpty()
        is JsonPrimitive -> !value.isString && value.booleanOrNull == null && value.doubleOrNull == null && value.content.isBlank() ||
            (value.isString && value.content.isBlank())
        is JsonObject -> value.isEmpty()
    }

    private fun canonicalOp(op: String): String = when (op) {
        "eq", "equals" -> "equals"
        "neq", "notEquals" -> "notEquals"
        "gt", "greaterThan" -> "greaterThan"
        "gte", "greaterThanOrEqual" -> "greaterThanOrEqual"
        "lt", "lessThan" -> "lessThan"
        "lte", "lessThanOrEqual" -> "lessThanOrEqual"
        "includes", "contains" -> "contains"
        "not_includes" -> "notContains"
        "exists" -> "exists"
        "not_exists", "isEmpty" -> "isEmpty"
        "in" -> "in"
        "not_in" -> "notIn"
        else -> op
    }

    fun evaluateCondition(cond: QuestionCondition, answers: Map<String, JsonElement>): Boolean {
        val actual = answers[cond.questionId]
        val expected = cond.value
        return when (canonicalOp(cond.operator)) {
            "equals" -> elementEquals(actual, expected)
            "notEquals" -> !elementEquals(actual, expected)
            "greaterThan" -> {
                val a = toDouble(actual); val b = toDouble(expected)
                a != null && b != null && a > b
            }
            "greaterThanOrEqual" -> {
                val a = toDouble(actual); val b = toDouble(expected)
                a != null && b != null && a >= b
            }
            "lessThan" -> {
                val a = toDouble(actual); val b = toDouble(expected)
                a != null && b != null && a < b
            }
            "lessThanOrEqual" -> {
                val a = toDouble(actual); val b = toDouble(expected)
                a != null && b != null && a <= b
            }
            "contains" -> when (actual) {
                is JsonArray -> actual.any { elementEquals(it, expected) }
                is JsonPrimitive -> expected is JsonPrimitive && actual.content.contains(expected.content)
                else -> false
            }
            "notContains" -> !evaluateCondition(cond.copy(operator = "contains"), answers)
            "exists" -> !isBlankAnswer(actual)
            "isEmpty" -> isBlankAnswer(actual)
            "in" -> expected is JsonArray && expected.any { elementEquals(actual, it) }
            "notIn" -> expected !is JsonArray || expected.none { elementEquals(actual, it) }
            else -> false
        }
    }

    private fun evalItem(el: JsonElement, answers: Map<String, JsonElement>, depth: Int): Boolean {
        val obj = el as? JsonObject ?: return true
        return if ("questionId" in obj) {
            val cond = runCatching { json.decodeFromJsonElement(QuestionCondition.serializer(), obj) }.getOrNull() ?: return true
            evaluateCondition(cond, answers)
        } else {
            val grp = runCatching { json.decodeFromJsonElement(ConditionGroup.serializer(), obj) }.getOrNull()
            evaluateConditionGroup(grp, answers, depth + 1)
        }
    }

    fun evaluateConditionGroup(group: ConditionGroup?, answers: Map<String, JsonElement>, depth: Int = 0): Boolean {
        if (group == null) return true
        if (depth > 12) return false
        if (group.all.isEmpty() && group.any.isEmpty()) return true
        val allOk = group.all.all { evalItem(it, answers, depth) }
        val anyOk = group.any.isEmpty() || group.any.any { evalItem(it, answers, depth) }
        return allOk && anyOk
    }

    fun visibleQuestions(template: Template, answers: Map<String, JsonElement>): List<TemplateQuestion> =
        template.questions.sortedBy { it.order }.filter { q ->
            q.conditions.all { evaluateCondition(it, answers) } && evaluateConditionGroup(q.visibleWhen, answers)
        }

    fun missingRequired(template: Template, answers: Map<String, JsonElement>): List<TemplateQuestion> =
        visibleQuestions(template, answers).filter { q ->
            q.required && q.type != "info" && if (q.type == "boolean") answers[q.id] == null else isBlankAnswer(answers[q.id])
        }

    fun validateAnswer(q: TemplateQuestion, value: JsonElement?): String? {
        if (isBlankAnswer(value)) {
            return if (q.required && q.type != "boolean") "This answer is required." else null
        }
        if (q.type in listOf("number", "currency", "rating")) {
            val num = toDouble(value) ?: return "Enter a number."
            q.validation?.min?.let { if (num < it) return "Must be at least ${it.toInt()}." }
            q.validation?.max?.let { if (num > it) return "Must be at most ${it.toInt()}." }
        }
        val str = (value as? JsonPrimitive)?.contentOrNull
        val maxLen = q.validation?.maxLength
        if (str != null && maxLen != null && str.length > maxLen) {
            return "Keep it under $maxLen characters."
        }
        return null
    }

    data class QuestionnaireProgress(val answered: Int, val total: Int, val percent: Int, val missing: Int)

    fun progress(template: Template, answers: Map<String, JsonElement>): QuestionnaireProgress {
        val answerable = visibleQuestions(template, answers).filter { it.type != "info" }
        val answered = answerable.count { q ->
            !isBlankAnswer(answers[q.id]) || (q.type == "boolean" && answers[q.id] != null)
        }
        val pct = if (answerable.isEmpty()) 0 else kotlin.math.round((answered.toDouble() / answerable.size) * 100.0).toInt()
        return QuestionnaireProgress(answered, answerable.size, pct, missingRequired(template, answers).size)
    }

    data class SectionWithQuestions(val section: TemplateSection, val questions: List<TemplateQuestion>)

    fun sectionsWithQuestions(template: Template, answers: Map<String, JsonElement>): List<SectionWithQuestions> {
        val visible = visibleQuestions(template, answers)
        return template.sections.sortedBy { it.order }.mapNotNull { sec ->
            val qs = visible.filter { it.section == sec.id }
            if (qs.isEmpty()) null else SectionWithQuestions(sec, qs)
        }
    }

    fun summarize(template: Template, answers: Map<String, JsonElement>): String {
        return visibleQuestions(template, answers)
            .filter { it.type != "info" && !isBlankAnswer(answers[it.id]) }
            .joinToString("\n") { q ->
                val v = answers[q.id]
                fun labelFor(raw: String): String = q.options.firstOrNull { it.value == raw }?.label ?: raw
                val display = when (v) {
                    is JsonArray -> v.mapNotNull { it.jsonPrimitive.contentOrNull }.joinToString(", ") { labelFor(it) }
                    is JsonPrimitive -> v.booleanOrNull?.let { if (it) "Yes" else "No" } ?: labelFor(v.content)
                    else -> v.toString()
                }
                "${q.label} $display"
            }
    }
}
