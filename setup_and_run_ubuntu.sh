#!/usr/bin/env bash
set -e

echo "=========================================================="
echo " SWE 307 Big Data Project #2 - Servis Başlatma Betiği"
echo "=========================================================="

echo "[1/4] MySQL Servisi başlatılıyor (Port 3306)..."
sudo service mysql start

echo "[2/4] Redis Servisi başlatılıyor (Port 6379)..."
sudo service redis-server start
redis-cli ping

echo "[3/4] Hadoop HDFS kontrol ediliyor (Port 9000)..."
sudo service ssh start
if ! jps | grep -q "NameNode"; then
    if [ -d "$HOME/hadoop" ]; then
        $HOME/hadoop/sbin/start-dfs.sh
    else
        echo "UYARI: $HOME/hadoop bulunamadı. Lütfen önce Hadoop kurulum adımını tamamlayın."
    fi
fi

echo "[4/4] Ollama Servisi kontrol ediliyor (Port 11434)..."
if ! pgrep -x "ollama" > /dev/null; then
    nohup ollama serve > /tmp/ollama.log 2>&1 &
    sleep 2
fi

echo "=========================================================="
echo " Spring Boot (Gradle) Uygulaması Başlatılıyor (Port 8080)"
echo " Tarayıcıdan açın: http://localhost:8080"
echo "=========================================================="
gradle bootRun
