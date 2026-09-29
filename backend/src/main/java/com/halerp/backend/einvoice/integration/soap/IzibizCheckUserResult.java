package com.halerp.backend.einvoice.integration.soap;

/** No USER element means not registered; a present USER carries correlated, validated evidence. */
record IzibizCheckUserResult(boolean registered, String identifier, String alias, String title) {}
