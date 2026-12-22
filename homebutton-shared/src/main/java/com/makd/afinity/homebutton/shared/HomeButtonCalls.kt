package com.makd.afinity.homebutton.shared

interface HomeButtonControls {
    fun state(): HelperState

    fun tryOut(caller: String?)

    fun keep(caller: String?)

    fun turnOff()

    fun onStopNoticeSeen()

    fun stayOnTvHome()
}

sealed interface HomeButtonReply {
    data class State(val state: HelperState) : HomeButtonReply

    data object Refused : HomeButtonReply

    data object UnknownMethod : HomeButtonReply
}

class HomeButtonCalls(private val controls: HomeButtonControls) {

    fun handle(method: String, caller: String?, isSameSigner: Boolean): HomeButtonReply {
        if (!isSameSigner) return HomeButtonReply.Refused
        when (method) {
            HomeButtonProtocol.METHOD_STATE -> Unit
            HomeButtonProtocol.METHOD_TRY_OUT -> controls.tryOut(caller)
            HomeButtonProtocol.METHOD_KEEP -> controls.keep(caller)
            HomeButtonProtocol.METHOD_TURN_OFF -> controls.turnOff()
            HomeButtonProtocol.METHOD_STOP_NOTICE_SEEN -> controls.onStopNoticeSeen()
            HomeButtonProtocol.METHOD_STAY_ON_TV_HOME -> controls.stayOnTvHome()
            else -> return HomeButtonReply.UnknownMethod
        }
        return HomeButtonReply.State(controls.state())
    }
}
