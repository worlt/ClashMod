package com.github.kr328.clash.util

import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.nodes.MappingNode
import org.yaml.snakeyaml.nodes.ScalarNode
import org.yaml.snakeyaml.nodes.SequenceNode
import java.io.Reader

// Inspect scalar entries only. Never instantiate YAML objects or render unrelated fields.
internal fun savedRules(reader: Reader): List<String> {
    val options = LoaderOptions().apply {
        maxAliasesForCollections = 20
        codePointLimit = 8 * 1024 * 1024
        nestingDepthLimit = 64
    }
    val root = Yaml(options).compose(reader) as MappingNode
    val field = root.value.singleOrNull { (it.keyNode as? ScalarNode)?.value == "rules" }
        ?: return emptyList()
    val entries = (field.valueNode as SequenceNode).value
    return entries.map { entry ->
        val rule = (entry as ScalarNode).value
        if (rule.contains("IN-USER", ignoreCase = true) || rule.contains("://")) "…" else rule
    }
}
