import { createSlice, type PayloadAction } from "@reduxjs/toolkit"
import { reloadPrivateServerInfos, reloadPublicServerInfos } from "@/app/server/thunks"
import type { PrivateServerInfo, PublicServerInfo } from "@/app/types"

interface ServerState {
    publicServerInfos?: PublicServerInfo
    privateServerInfos?: PrivateServerInfo
    webSocketConnected: boolean
}

const initialState: ServerState = {
    webSocketConnected: false,
}

export const serverSlice = createSlice({
    name: "server",
    initialState,
    reducers: {
        setWebSocketConnected: (state, action: PayloadAction<boolean>) => {
            state.webSocketConnected = action.payload
        },
    },
    extraReducers: builder => {
        builder.addCase(reloadPublicServerInfos.fulfilled, (state, action) => {
            state.publicServerInfos = action.payload
        })
        builder.addCase(reloadPrivateServerInfos.fulfilled, (state, action) => {
            state.privateServerInfos = action.payload
        })
    },
})

export const { setWebSocketConnected } = serverSlice.actions
