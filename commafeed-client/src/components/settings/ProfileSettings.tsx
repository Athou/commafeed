import { useLingui } from "@lingui/react"
import { Trans } from "@lingui/react/macro"
import { Anchor, Box, Button, Divider, Group, Input, PasswordInput, Stack, Text, TextInput } from "@mantine/core"
import { useForm } from "@mantine/form"
import { openConfirmModal } from "@mantine/modals"
import { useEffect } from "react"
import { useAsyncCallback } from "react-async-hook"
import { TbDeviceFloppy, TbKey, TbKeyOff, TbTrash } from "react-icons/tb"
import { client, errorToStrings } from "@/app/client"
import { redirectToLogin, redirectToSelectedSource } from "@/app/redirect/thunks"
import { useAppDispatch, useAppSelector } from "@/app/store"
import type { ProfileModificationRequest } from "@/app/types"
import { reloadProfile } from "@/app/user/thunks"
import { Alert } from "@/components/Alert"
import { useValidationRules } from "@/hooks/useValidationRules"

interface FormData extends ProfileModificationRequest {
    newPasswordConfirmation?: string
}

export function ProfileSettings() {
    const profile = useAppSelector(state => state.user.profile)
    const serverInfos = useAppSelector(state => state.server.publicServerInfos)
    const dispatch = useAppDispatch()
    const { _ } = useLingui()
    const validationRules = useValidationRules()

    const form = useForm<FormData>({
        validate: {
            newPassword: validationRules.password,
            newPasswordConfirmation: (value, values) => validationRules.passwordConfirmation(value, values.newPassword),
        },
        validateInputOnChange: true,
    })
    const { setValues } = form

    const saveProfile = useAsyncCallback(client.user.saveProfile, {
        onSuccess: () => {
            dispatch(reloadProfile())
            dispatch(redirectToSelectedSource())
        },
    })
    const generateApiKey = useAsyncCallback(client.user.generateApiKey, {
        onSuccess: () => {
            dispatch(reloadProfile())
        },
    })
    const revokeApiKey = useAsyncCallback(client.user.revokeApiKey, {
        onSuccess: () => {
            dispatch(reloadProfile())
        },
    })
    const deleteProfile = useAsyncCallback(client.user.deleteProfile, {
        onSuccess: () => {
            dispatch(redirectToLogin())
        },
    })

    const openDeleteProfileModal = () =>
        openConfirmModal({
            title: <Trans>Delete account</Trans>,
            children: (
                <Text size="sm">
                    <Trans>Are you sure you want to delete your account? There's no turning back!</Trans>
                </Text>
            ),
            labels: { confirm: <Trans>Confirm</Trans>, cancel: <Trans>Cancel</Trans> },
            confirmProps: { color: "red" },
            onConfirm: () => {
                deleteProfile.execute()
            },
        })

    const openRevokeApiKeyModal = () =>
        openConfirmModal({
            title: <Trans>Revoke API key</Trans>,
            children: (
                <Text size="sm">
                    <Trans>
                        Are you sure you want to revoke your API key? Applications using it will no longer be able to
                        access your account.
                    </Trans>
                </Text>
            ),
            labels: { confirm: <Trans>Confirm</Trans>, cancel: <Trans>Cancel</Trans> },
            confirmProps: { color: "red" },
            onConfirm: () => {
                revokeApiKey.execute()
            },
        })

    useEffect(() => {
        if (!profile) return
        setValues({
            currentPassword: "",
            email: profile.email ?? "",
        })
    }, [setValues, profile])

    return (
        <>
            {saveProfile.error && (
                <Box mb="md">
                    <Alert messages={errorToStrings(saveProfile.error)} />
                </Box>
            )}

            {generateApiKey.error && (
                <Box mb="md">
                    <Alert messages={errorToStrings(generateApiKey.error)} />
                </Box>
            )}

            {revokeApiKey.error && (
                <Box mb="md">
                    <Alert messages={errorToStrings(revokeApiKey.error)} />
                </Box>
            )}

            {deleteProfile.error && (
                <Box mb="md">
                    <Alert messages={errorToStrings(deleteProfile.error)} />
                </Box>
            )}

            <form onSubmit={form.onSubmit(saveProfile.execute)}>
                <Stack>
                    <TextInput label={<Trans>User name</Trans>} readOnly value={profile?.name} />
                    <Group align="flex-end">
                        <TextInput
                            flex={1}
                            label={<Trans>API key</Trans>}
                            description={
                                <Trans>
                                    This is your API key. It can be used for some read-only API operations and grants
                                    access to the Fever API and the Google Reader API.
                                </Trans>
                            }
                            readOnly
                            value={profile?.apiKey ?? ""}
                        />
                        {profile?.apiKey ? (
                            <Button
                                color="red"
                                leftSection={<TbKeyOff size={16} />}
                                onClick={() => openRevokeApiKeyModal()}
                                loading={revokeApiKey.loading}
                            >
                                <Trans>Revoke</Trans>
                            </Button>
                        ) : (
                            <Button
                                leftSection={<TbKey size={16} />}
                                onClick={async () => await generateApiKey.execute()}
                                loading={generateApiKey.loading}
                            >
                                <Trans>Generate</Trans>
                            </Button>
                        )}
                    </Group>

                    <Input.Wrapper
                        label={<Trans>OPML export</Trans>}
                        description={
                            <Trans>
                                Export your subscriptions and categories as an OPML file that can be imported in other
                                feed reading services
                            </Trans>
                        }
                    >
                        <Box>
                            <Anchor href="rest/feed/export" download="commafeed.opml">
                                <Trans>Download</Trans>
                            </Anchor>
                        </Box>
                    </Input.Wrapper>

                    <Input.Wrapper
                        label={<Trans>Fever API</Trans>}
                        description={
                            <Trans>
                                CommaFeed is compatible with the Fever API. Use the following URL in your
                                Fever-compatible mobile client. Login with your username and your <u>API key</u>.
                            </Trans>
                        }
                    >
                        <Box>
                            <Anchor href={`rest/fever/user/${profile?.id}`} target="_blank">
                                <Trans>Fever API URL</Trans>
                            </Anchor>
                        </Box>
                    </Input.Wrapper>

                    <Input.Wrapper
                        label={<Trans>Google Reader API</Trans>}
                        description={
                            <Trans>
                                CommaFeed is compatible with the Google Reader API. Use the following URL in your Google
                                Reader-compatible mobile client. Login with your username and your <u>API key</u>.
                            </Trans>
                        }
                    >
                        <Box>
                            <Anchor href="rest/googlereader" target="_blank">
                                <Trans>Google Reader API URL</Trans>
                            </Anchor>
                        </Box>
                    </Input.Wrapper>

                    {!profile?.oidc && (
                        <>
                            <Divider />

                            <PasswordInput
                                label={<Trans>Current password</Trans>}
                                description={<Trans>Enter your current password to change profile settings</Trans>}
                                required
                                {...form.getInputProps("currentPassword")}
                            />
                            <TextInput
                                type="email"
                                label={<Trans>E-mail</Trans>}
                                {...form.getInputProps("email")}
                                required={serverInfos?.emailAddressRequired}
                            />
                            <PasswordInput
                                label={<Trans>New password</Trans>}
                                description={
                                    <Trans>Changing password will generate a new API key if you have one</Trans>
                                }
                                {...form.getInputProps("newPassword")}
                            />
                            <PasswordInput
                                label={<Trans>Confirm password</Trans>}
                                {...form.getInputProps("newPasswordConfirmation")}
                            />
                        </>
                    )}

                    <Group>
                        <Button variant="default" onClick={async () => await dispatch(redirectToSelectedSource())}>
                            <Trans>Cancel</Trans>
                        </Button>
                        {!profile?.oidc && (
                            <>
                                <Button
                                    type="submit"
                                    leftSection={<TbDeviceFloppy size={16} />}
                                    loading={saveProfile.loading}
                                >
                                    <Trans>Save</Trans>
                                </Button>
                                <Divider orientation="vertical" />
                            </>
                        )}
                        <Button
                            color="red"
                            leftSection={<TbTrash size={16} />}
                            onClick={() => openDeleteProfileModal()}
                            loading={deleteProfile.loading}
                        >
                            <Trans>Delete account</Trans>
                        </Button>
                    </Group>
                </Stack>
            </form>
        </>
    )
}
