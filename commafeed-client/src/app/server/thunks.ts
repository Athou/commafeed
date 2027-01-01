import { createAppAsyncThunk } from "@/app/async-thunk"
import { client } from "@/app/client"

export const reloadPublicServerInfos = createAppAsyncThunk(
    "server/publicInfos",
    async () => await client.server.getPublicServerInfos().then(r => r.data)
)

export const reloadPrivateServerInfos = createAppAsyncThunk(
    "server/privateInfos",
    async () => await client.server.getPrivateServerInfos().then(r => r.data)
)
