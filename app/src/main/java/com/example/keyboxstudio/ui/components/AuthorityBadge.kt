package com.example.keyboxstudio.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.keyboxstudio.crypto.RootAuthority

@Composable
fun AuthorityBadge(
    authority: RootAuthority,
    modifier: Modifier = Modifier
) {
    val (containerColor, contentColor) = when (authority) {
        RootAuthority.GOOGLE -> Color(0xFF1B5E20) to Color(0xFFE8F5E9)
        RootAuthority.KNOX -> Color(0xFF0D47A1) to Color(0xFFE3F2FD)
        RootAuthority.AOSP -> Color(0xFFE65100) to Color(0xFFFFF3E0)
        RootAuthority.UNKNOWN,
        RootAuthority.NONE -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = containerColor
    ) {
        Text(
            text = authority.displayName,
            color = contentColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}