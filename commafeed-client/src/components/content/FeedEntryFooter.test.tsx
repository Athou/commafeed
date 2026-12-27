import { setupI18n } from "@lingui/core"
import { I18nProvider } from "@lingui/react"
import { MantineProvider } from "@mantine/core"
import { configureStore } from "@reduxjs/toolkit"
import { cleanup, render } from "@testing-library/react/pure"
import { Provider } from "react-redux"
import { afterEach, describe, expect, it } from "vitest"
import { reducers, store } from "@/app/store"
import type { Entry } from "@/app/types"
import { FeedEntryFooter } from "./FeedEntryFooter"

const i18n = setupI18n({ locale: "en", messages: { en: {} } })

describe("FeedEntryFooter shortcuts", () => {
    afterEach(cleanup)

    it.each([
        { selectedEntryId: "1", markable: true, shortcuts: ["M", "S", "V"] },
        { selectedEntryId: "1", markable: false, shortcuts: ["V"] },
        { selectedEntryId: "2", markable: true, shortcuts: [] },
        { selectedEntryId: undefined, markable: true, shortcuts: [] },
    ])("selectedEntryId=$selectedEntryId, markable=$markable", ({ selectedEntryId, markable, shortcuts }) => {
        const initial = store.getState()
        const testStore = configureStore({
            reducer: reducers,
            preloadedState: { ...initial, entries: { ...initial.entries, selectedEntryId } },
        })
        const entry: Entry = {
            id: "1",
            guid: "story",
            title: "Story",
            content: "Body",
            feedName: "News",
            tags: [],
            read: false,
            starred: false,
            markable,
            feedId: "2",
            feedLink: "",
            feedUrl: "",
            iconUrl: "",
            url: "https://example.org",
            rtl: false,
            date: 0,
            insertedDate: 0,
        }
        const { container } = render(
            <Provider store={testStore}>
                <I18nProvider i18n={i18n}>
                    <MantineProvider>
                        <FeedEntryFooter entry={entry} />
                    </MantineProvider>
                </I18nProvider>
            </Provider>
        )

        const actions = container.querySelectorAll("[aria-keyshortcuts]")
        expect(Array.from(actions, action => action.getAttribute("aria-keyshortcuts"))).toEqual(shortcuts)
    })
})
