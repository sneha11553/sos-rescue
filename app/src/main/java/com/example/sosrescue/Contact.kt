package com.example.sosrescue
/**
* PURPOSE: Data model that represents a single emergency contact.
* This is a simple data class — it just holds the information
* for one contact. Used everywhere in the app wherever contacts
* are saved, loaded, or displayed.
*/
data class Contact(
    val id: Int,
    val name: String,
    val phone: String,
    val relation: String
)