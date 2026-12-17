package com.github.kr328.clash.design.adapter

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.TextView
import com.github.kr328.clash.design.R
import com.github.kr328.clash.design.util.layoutInflater

// Keep composite and unfamiliar rules verbatim. A trailing option is not a policy.
internal fun ruleColumns(rule: String): Pair<String, String> {
    val parts = rule.split(',', limit = 5).map(String::trim)
    val fields = if (parts.first().equals("MATCH", true)) 2 else 3
    val hasOption = parts.size == fields + 1 && parts.last().equals("no-resolve", true)
    if ((parts.size != fields && !hasOption) || '(' in rule || parts.any { it.isEmpty() }) {
        return rule to ""
    }
    val condition = parts.take(fields - 1).joinToString(", ") + if (hasOption) ", ${parts.last()}" else ""
    return condition to parts[fields - 1]
}

internal class RuleAdapter(context: Context, rules: List<String>) :
    ArrayAdapter<String>(context, R.layout.cmod_rule, rules) {
    override fun areAllItemsEnabled() = false
    override fun isEnabled(position: Int) = false

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val row = convertView ?: context.layoutInflater.inflate(R.layout.cmod_rule, parent, false)
        val (condition, policy) = ruleColumns(getItem(position).orEmpty())
        row.findViewById<TextView>(R.id.condition).text = condition
        row.findViewById<TextView>(R.id.policy).apply {
            text = policy
            visibility = if (policy.isEmpty()) View.GONE else View.VISIBLE
        }
        return row
    }
}
