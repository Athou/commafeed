import { msg } from "@lingui/core/macro"
import { useLingui } from "@lingui/react"
import { Button, CloseButton, Group, Indicator, Popover, Stack, TextInput } from "@mantine/core"
import { useForm } from "@mantine/form"
import { useEffect } from "react"
import { TbSearch } from "react-icons/tb"
import { filterEntries } from "@/app/entries/thunks"
import { useAppDispatch, useAppSelector } from "@/app/store"
import { ActionButton } from "@/components/ActionButton"

const iconSize = 18

export function EntrySearch() {
    const publicationDates = useAppSelector(state => state.entries.publicationDates)
    const searchFromStore = useAppSelector(state => state.entries.search)
    const dispatch = useAppDispatch()
    const { _ } = useLingui()

    const searchForm = useForm({
        initialValues: { search: "", from: "", to: "" },
        validate: {
            to: (value, values) =>
                value && values.from && value < values.from ? _(msg`End date must be on or after start date`) : null,
        },
    })
    const { setValues } = searchForm

    useEffect(() => {
        setValues({
            search: searchFromStore ?? "",
            from: publicationDates?.from ?? "",
            to: publicationDates?.to ?? "",
        })
    }, [setValues, searchFromStore, publicationDates])

    return (
        <Popover>
            <Popover.Target>
                <Indicator disabled={!searchFromStore && !publicationDates?.from && !publicationDates?.to}>
                    <ActionButton icon={<TbSearch size={iconSize} />} label={msg`Search`} />
                </Indicator>
            </Popover.Target>
            <Popover.Dropdown>
                <form
                    onSubmit={searchForm.onSubmit(async values => {
                        await dispatch(filterEntries(values))
                    })}
                >
                    <Stack gap="sm">
                        <TextInput
                            placeholder={_(msg`Search`)}
                            {...searchForm.getInputProps("search")}
                            leftSection={<TbSearch size={iconSize} />}
                            rightSection={
                                <CloseButton
                                    aria-label={_(msg`Clear search`)}
                                    onClick={() => {
                                        searchForm.setFieldValue("search", "")
                                        dispatch(
                                            filterEntries({
                                                from: publicationDates?.from ?? "",
                                                to: publicationDates?.to ?? "",
                                                search: "",
                                            })
                                        )
                                    }}
                                />
                            }
                            autoFocus
                        />
                        <TextInput
                            type="date"
                            label={_(msg`Published from`)}
                            max={searchForm.values.to || undefined}
                            {...searchForm.getInputProps("from")}
                        />
                        <TextInput
                            type="date"
                            label={_(msg`Published through`)}
                            min={searchForm.values.from || undefined}
                            {...searchForm.getInputProps("to")}
                        />
                        <Group justify="space-between">
                            <Button
                                variant="subtle"
                                onClick={() => dispatch(filterEntries({ search: "", from: "", to: "" }))}
                            >
                                {_(msg`Clear filters`)}
                            </Button>
                            <Button type="submit">{_(msg`Apply`)}</Button>
                        </Group>
                    </Stack>
                </form>
            </Popover.Dropdown>
        </Popover>
    )
}
