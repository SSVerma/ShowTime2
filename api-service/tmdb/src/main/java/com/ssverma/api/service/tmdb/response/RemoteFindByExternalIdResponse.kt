package com.ssverma.api.service.tmdb.response

import com.google.gson.annotations.SerializedName

class RemoteFindByExternalIdResponse(
    @SerializedName("movie_results")
    val movieResults: List<RemoteMovie>?,

    @SerializedName("tv_results")
    val tvResults: List<RemoteTvShow>?
)
