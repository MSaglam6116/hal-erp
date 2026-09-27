package com.halerp.backend.einvoice.integration.soap;

/** A blank/empty {@code alias} means the VKN was not found in GİB's e-Fatura mükellef registry. */
record IzibizCheckUserResult(boolean registered, String alias, String title) {}
