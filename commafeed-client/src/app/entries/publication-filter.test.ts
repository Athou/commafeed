import { configureStore } from "@reduxjs/toolkit"
import type { AxiosResponse } from "axios"
import { beforeEach, describe, expect, it, vi } from "vitest"
import { client } from "@/app/client"
import { publicationDateRequest } from "@/app/entries/publication-dates"
import {
    filterEntries,
    loadEntries,
    loadMoreEntries,
    markAllAsReadWithConfirmationIfRequired,
    reloadEntries,
} from "@/app/entries/thunks"
import { reducers } from "@/app/store"
import type { Entries, Entry } from "@/app/types"

vi.mock(import("@/app/client"))

describe("publication date filtering", () => {
    beforeEach(() => {
        vi.resetAllMocks()
        vi.mocked(client.category.getEntries).mockResolvedValue({
            data: { entries: [{ id: "1", read: false } as Entry], hasMore: true },
        } as AxiosResponse<Entries>)
    })

    it("sends dates with keywords on the first and subsequent pages and refresh", async () => {
        const store = configureStore({ reducer: reducers })
        const dates = { from: "2026-03-01", to: "2026-03-31" }
        await store.dispatch(filterEntries({ search: "release", ...dates }))
        expect(client.category.getEntries).toHaveBeenLastCalledWith(
            expect.objectContaining({
                ...publicationDateRequest(dates),
                keywords: "release",
                offset: 0,
            })
        )
        await store.dispatch(loadMoreEntries())
        expect(client.category.getEntries).toHaveBeenLastCalledWith(
            expect.objectContaining({
                ...publicationDateRequest(dates),
                keywords: "release",
                offset: 1,
            })
        )
        await store.dispatch(reloadEntries())
        expect(client.category.getEntries).toHaveBeenLastCalledWith(
            expect.objectContaining({
                ...publicationDateRequest(dates),
                keywords: "release",
                offset: 0,
            })
        )
    })

    it("clears dates when navigating to another source", async () => {
        const store = configureStore({ reducer: reducers })
        await store.dispatch(filterEntries({ search: "", from: "2026-03-01", to: "2026-03-31" }))
        await store.dispatch(loadEntries({ source: { type: "category", id: "other" }, clearSearch: true }))
        expect(client.category.getEntries).toHaveBeenLastCalledWith(
            expect.objectContaining({
                id: "other",
                publishedFrom: undefined,
                publishedBefore: undefined,
            })
        )
    })

    it("passes the active date range to mark all as read", async () => {
        const store = configureStore({ reducer: reducers })
        const dates = { from: "2026-03-01", to: "2026-03-31" }
        await store.dispatch(filterEntries({ search: "", ...dates }))
        await store.dispatch(markAllAsReadWithConfirmationIfRequired())
        expect(client.category.markEntries).toHaveBeenCalledWith(expect.objectContaining(publicationDateRequest(dates)))
    })
})
