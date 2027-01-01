package com.makd.afinity.data.models.audiobookshelf

class AbsRequestException(val status: Int, val serverMessage: String?) :
    Exception("Audiobookshelf answered $status")

class AbsUnconfirmedException(cause: Throwable) :
    Exception("Audiobookshelf did not confirm the request", cause)

class AbsBackupFileException : Exception("Not an Audiobookshelf backup file")

class AbsEreaderNameTakenException : Exception("Another e-reader has this name")

class AbsOnlySignInMethodException : Exception("The server needs at least one sign-in method")

class AbsPasswordSignInOffException : Exception("The server doesn't accept passwords")

class AbsTooManyEpisodesException : Exception("Too many episodes for one request")

class AbsPodcastListException : Exception("Not a podcast list")

class AbsPathTakenException(val itemTitle: String?) :
    Exception("Audiobookshelf already has something in this folder")

class AbsItemFilesInUseException : Exception("Audiobookshelf is working on cached item files")
