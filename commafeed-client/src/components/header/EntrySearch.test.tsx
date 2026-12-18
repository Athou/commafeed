import { setupI18n } from "@lingui/core"
import { I18nProvider } from "@lingui/react"
import { MantineProvider } from "@mantine/core"
import { configureStore } from "@reduxjs/toolkit"
import { cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react"
import userEvent from "@testing-library/user-event"
import type { AxiosResponse } from "axios"
import { Provider } from "react-redux"
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest"
import { client } from "@/app/client"
import { reducers } from "@/app/store"
import type { Entries } from "@/app/types"
import { EntrySearch } from "@/components/header/EntrySearch"

vi.mock(import("@/app/client"))

describe("entry search", () => {
    beforeEach(() => {
        vi.resetAllMocks()
        vi.mocked(client.category.getEntries).mockResolvedValue({
            data: { entries: [], hasMore: false },
        } as unknown as AxiosResponse<Entries>)
    })
    afterEach(cleanup)

    it("applies a date range and keywords, then clears all filters", async () => {
        const store = configureStore({ reducer: reducers })
        render(
            <I18nProvider i18n={setupI18n({ locale: "en", messages: { en: {} } })}>
                <MantineProvider env="test">
                    <Provider store={store}>
                        <EntrySearch />
                    </Provider>
                </MantineProvider>
            </I18nProvider>
        )
        const user = userEvent.setup()
        await user.click(screen.getByRole("button", { name: "Search" }))
        fireEvent.change(await screen.findByLabelText("Published from"), { target: { value: "2026-03-01" } })
        fireEvent.change(screen.getByLabelText("Published through"), { target: { value: "2026-03-31" } })
        await user.type(screen.getByPlaceholderText("Search"), "release")
        await user.click(screen.getByRole("button", { name: "Apply" }))
        await waitFor(() =>
            expect(client.category.getEntries).toHaveBeenLastCalledWith(
                expect.objectContaining({
                    keywords: "release",
                    publishedFrom: new Date(2026, 2, 1).getTime(),
                    publishedBefore: new Date(2026, 3, 1).getTime(),
                })
            )
        )
        await user.click(screen.getByRole("button", { name: "Clear filters" }))
        await waitFor(() => expect(screen.getByLabelText("Published from")).toHaveValue(""))
        expect(screen.getByLabelText("Published through")).toHaveValue("")
        expect(client.category.getEntries).toHaveBeenLastCalledWith(
            expect.objectContaining({ publishedFrom: undefined, publishedBefore: undefined, keywords: "" })
        )
    })
})
