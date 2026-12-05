{{/*
Expand the name of the chart.
*/}}
{{- define "realworld.name" -}}
{{- default .Chart.Name .Values.nameOverride | trunc 63 | trimSuffix "-" }}
{{- end }}

{{/*
Create a default fully qualified app name, leaving room for component suffixes (e.g. "-postgres-data").
*/}}
{{- define "realworld.fullname" -}}
{{- if .Values.fullnameOverride }}
{{- .Values.fullnameOverride | trunc 49 | trimSuffix "-" }}
{{- else }}
{{- $name := default .Chart.Name .Values.nameOverride }}
{{- if contains $name .Release.Name }}
{{- .Release.Name | trunc 49 | trimSuffix "-" }}
{{- else }}
{{- printf "%s-%s" .Release.Name $name | trunc 49 | trimSuffix "-" }}
{{- end }}
{{- end }}
{{- end }}

{{/*
Create chart name and version as used by the chart label.
*/}}
{{- define "realworld.chart" -}}
{{- printf "%s-%s" .Chart.Name .Chart.Version | replace "+" "_" | trunc 63 | trimSuffix "-" }}
{{- end }}

{{/*
Common labels applied to all resources.
*/}}
{{- define "realworld.labels" -}}
helm.sh/chart: {{ include "realworld.chart" . }}
app.kubernetes.io/name: {{ include "realworld.name" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
{{- if .Chart.AppVersion }}
app.kubernetes.io/version: {{ .Chart.AppVersion | quote }}
{{- end }}
{{- end }}

{{/*
Selector labels for a component. Pass (dict "root" . "component" "<name>").
*/}}
{{- define "realworld.selectorLabels" -}}
app.kubernetes.io/name: {{ include "realworld.name" .root }}
app.kubernetes.io/instance: {{ .root.Release.Name }}
app.kubernetes.io/component: {{ .component }}
{{- end }}

{{- define "realworld.backendServiceName" -}}
{{- printf "%s-backend" (include "realworld.fullname" .) | trunc 63 | trimSuffix "-" }}
{{- end }}

{{- define "realworld.frontendServiceName" -}}
{{- printf "%s-frontend" (include "realworld.fullname" .) | trunc 63 | trimSuffix "-" }}
{{- end }}

{{- define "realworld.postgresServiceName" -}}
{{- printf "%s-postgres" (include "realworld.fullname" .) | trunc 63 | trimSuffix "-" }}
{{- end }}

{{- define "realworld.configMapName" -}}
{{- printf "%s-config" (include "realworld.fullname" .) | trunc 63 | trimSuffix "-" }}
{{- end }}

{{- define "realworld.secretName" -}}
{{- if .Values.secret.existingSecret }}
{{- .Values.secret.existingSecret }}
{{- else }}
{{- printf "%s-secret" (include "realworld.fullname" .) | trunc 63 | trimSuffix "-" }}
{{- end }}
{{- end }}

{{- define "realworld.dbHost" -}}
{{- if .Values.config.dbHost }}
{{- .Values.config.dbHost }}
{{- else if .Values.postgres.enabled }}
{{- include "realworld.postgresServiceName" . }}
{{- else }}
{{- fail "config.dbHost must be set when postgres.enabled is false" }}
{{- end }}
{{- end }}

{{- define "realworld.dbPort" -}}
{{- if and .Values.postgres.enabled (not .Values.config.dbHost) }}
{{- .Values.postgres.service.port | toString }}
{{- else }}
{{- .Values.config.dbPort | toString }}
{{- end }}
{{- end }}
